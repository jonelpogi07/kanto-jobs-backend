package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.exception.InsufficientGigCoinsException;
import com.kanto_jobs.kanto_jobs.repository.StayBookingRepository;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/** Status changes for a stay. Only CONFIRMED and CHECKED_IN hold rooms. */
@Service
@RequiredArgsConstructor
public class StayLifecycleService {
    private static final Logger log = LoggerFactory.getLogger(StayLifecycleService.class);
    private static final int AUTO_COMPLETE_DAYS_AFTER_CHECKOUT = 3;

    private final StayBookingRepository bookingRepo;
    private final UserRepository userRepo;
    private final GigCoinLedgerService gigCoinLedgerService;
    private final ChatNotificationService chatNotifications;

    @Transactional
    public void cancelByGuest(User guest, Long bookingId) {
        StayBooking booking = locked(bookingId);
        requireGuest(booking, guest);
        if (booking.getStatus() != StayStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a confirmed stay can be cancelled");
        }
        if (!ManilaTime.today().isBefore(booking.getCheckIn())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A stay can only be cancelled before its check-in date");
        }
        cancel(booking, guest, null);
        chatNotifications.postStayNotice(booking, fullName(guest) + " cancelled the stay. The rooms are free again.");
    }

    @Transactional
    public void cancelByOwner(User owner, Long bookingId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A cancellation reason is required");
        }
        StayBooking booking = locked(bookingId);
        requireOwner(booking, owner);
        if (booking.getStatus() != StayStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a confirmed stay can be cancelled");
        }
        cancel(booking, owner, reason.trim());
        Property property = booking.getProperty();
        property.setOwnerCancellationCount((property.getOwnerCancellationCount() == null ? 0 : property.getOwnerCancellationCount()) + 1);
        chatNotifications.postStayNotice(booking, "The property cancelled your stay: " + reason.trim());
    }

    @Transactional
    public void checkIn(User owner, Long bookingId) {
        StayBooking booking = locked(bookingId);
        requireOwner(booking, owner);
        if (booking.getStatus() != StayStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a confirmed stay can be checked in");
        }
        if (ManilaTime.today().isBefore(booking.getCheckIn())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The check-in date has not arrived");
        }
        booking.setStatus(StayStatus.CHECKED_IN);
        booking.setUpdatedAt(ManilaTime.now());
        bookingRepo.save(booking);
        chatNotifications.postStayNotice(booking, "Checked in. Enjoy your stay.");
    }

    @Transactional
    public void complete(User owner, Long bookingId) {
        StayBooking booking = locked(bookingId);
        requireOwner(booking, owner);
        if (booking.getStatus() == StayStatus.COMPLETED) return; // idempotent: a repeated press is not an error
        if (booking.getStatus() != StayStatus.CHECKED_IN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a checked-in stay can be completed");
        }
        if (ManilaTime.today().isBefore(booking.getCheckOut())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The check-out date has not arrived");
        }
        finish(booking);
    }

    @Transactional
    public void noShow(User owner, Long bookingId) {
        StayBooking booking = locked(bookingId);
        requireOwner(booking, owner);
        if (booking.getStatus() != StayStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a confirmed stay can be marked as a no-show");
        }
        if (ManilaTime.today().isBefore(booking.getCheckIn())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The check-in date has not arrived");
        }
        booking.setStatus(StayStatus.NO_SHOW);
        booking.setUpdatedAt(ManilaTime.now());
        bookingRepo.save(booking);
        chatNotifications.postStayNotice(booking, "The property marked this stay as a no-show.");
    }

    /** Completes stays nobody closed 3 days after checkout. Returns how many it completed. */
    @Scheduled(fixedDelay = 3_600_000)
    @Transactional
    public int autoCompleteDue() {
        LocalDate cutoff = ManilaTime.today().minusDays(AUTO_COMPLETE_DAYS_AFTER_CHECKOUT);
        List<StayBooking> due = bookingRepo.findDueForAutoComplete(cutoff);
        for (StayBooking booking : due) {
            finish(booking);
            chatNotifications.postStayNotice(booking, "Stay completed automatically " + AUTO_COMPLETE_DAYS_AFTER_CHECKOUT
                    + " days after check-out.");
        }
        return due.size();
    }

    /** Admin moderation: cancels the still-upcoming confirmed stays of a property. Checked-in stays stay as they are. */
    @Transactional
    public int cancelFutureForProperty(Property property, String reason) {
        List<StayBooking> future = bookingRepo.findFutureConfirmedByPropertyId(property.getId(), ManilaTime.today());
        for (StayBooking booking : future) {
            cancel(booking, null, reason);
            chatNotifications.postStayNotice(booking, "The property cancelled your stay: " + reason);
        }
        return future.size();
    }

    /** Moves a stay to COMPLETED and charges the owner once, inside the caller's transaction. */
    private void finish(StayBooking booking) {
        if (booking.getStatus() == StayStatus.COMPLETED) return; // idempotent: never charge twice
        booking.setStatus(StayStatus.COMPLETED);
        booking.setCompletedAt(ManilaTime.now());
        booking.setUpdatedAt(ManilaTime.now());
        bookingRepo.save(booking);
        chargeCompletion(booking);
    }

    private void chargeCompletion(StayBooking booking) {
        int fee = booking.getProperty().getCompletionGigCoinsDeduction() == null
                ? 0 : booking.getProperty().getCompletionGigCoinsDeduction();
        if (fee <= 0) return;
        User owner = userRepo.findByIdForUpdate(booking.getProperty().getOwner().getId()).orElse(null);
        if (owner == null) return;
        String description = "Completion fee for stay #" + booking.getId() + " (" + booking.getProperty().getName() + ")";
        try {
            gigCoinLedgerService.debitUser(owner, fee, TransactionType.COMPLETION_DEDUCTION_STAY, description, null, "system");
        } catch (InsufficientGigCoinsException e) {
            // Same as gig completion: take what is there and still complete the stay.
            log.warn("Stay #{} completion fee {} exceeds owner {} balance {}; charging the balance only",
                    booking.getId(), fee, owner.getId(), e.getCurrentBalance());
            if (e.getCurrentBalance() > 0) {
                gigCoinLedgerService.debitUser(owner, e.getCurrentBalance(), TransactionType.COMPLETION_DEDUCTION_STAY,
                        description, null, "system");
            }
        }
    }

    private void cancel(StayBooking booking, User cancelledBy, String reason) {
        booking.setStatus(StayStatus.CANCELLED);
        booking.setCancelledBy(cancelledBy);
        booking.setCancelledAt(ManilaTime.now());
        booking.setCancelReason(reason);
        booking.setUpdatedAt(ManilaTime.now());
        bookingRepo.save(booking);
    }

    private StayBooking locked(Long bookingId) {
        return bookingRepo.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static void requireGuest(StayBooking booking, User user) {
        if (!booking.getGuest().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the guest can do this");
        }
    }

    private static void requireOwner(StayBooking booking, User user) {
        if (!booking.getProperty().getOwner().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the property owner can do this");
        }
    }

    private static String fullName(User user) {
        return ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
                + (user.getLastName() == null ? "" : user.getLastName())).trim();
    }
}
