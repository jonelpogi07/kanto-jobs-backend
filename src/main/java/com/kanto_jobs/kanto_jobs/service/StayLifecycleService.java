package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.StayBookingRepository;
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

/** Status changes for a stay. CONFIRMED, CHECKED_IN and PENDING hold rooms. */
@Service
@RequiredArgsConstructor
public class StayLifecycleService {
    private static final Logger log = LoggerFactory.getLogger(StayLifecycleService.class);
    private static final int AUTO_COMPLETE_DAYS_AFTER_CHECKOUT = 3;

    private final StayBookingRepository bookingRepo;
    private final ChatNotificationService chatNotifications;
    private final StayAutoCompleteStep completionStep;

    /** One entry point for both sides: the guest cancels their booking, the owner cancels with a reason. */
    @Transactional
    public StayBooking cancel(User user, Long bookingId, String reason) {
        StayBooking booking = locked(bookingId);
        if (booking.getGuest().getId().equals(user.getId())) {
            cancelAsGuest(booking, user);
        } else if (booking.getProperty().getOwner().getId().equals(user.getId())) {
            cancelAsOwner(booking, user, reason);
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return booking;
    }

    private void cancelAsGuest(StayBooking booking, User guest) {
        if (booking.getStatus() != StayStatus.PENDING && booking.getStatus() != StayStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a pending or confirmed stay can be cancelled");
        }
        if (!ManilaTime.today().isBefore(booking.getCheckIn())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A stay can only be cancelled before its check-in date");
        }
        cancelBooking(booking, guest, null);
        chatNotifications.postStayNotice(booking, fullName(guest) + " cancelled the stay. The rooms are free again.",
                booking.getProperty().getOwner());
    }

    private void cancelAsOwner(StayBooking booking, User owner, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A cancellation reason is required");
        }
        if (booking.getStatus() != StayStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a confirmed stay can be cancelled");
        }
        cancelBooking(booking, owner, reason.trim());
        Property property = booking.getProperty();
        property.setOwnerCancellationCount((property.getOwnerCancellationCount() == null ? 0 : property.getOwnerCancellationCount()) + 1);
        chatNotifications.postStayNotice(booking, "The property cancelled your stay: " + reason.trim(), booking.getGuest());
    }

    /** The owner accepts a pending request: it becomes a confirmed booking. */
    @Transactional
    public void confirm(User owner, Long bookingId) {
        StayBooking booking = locked(bookingId);
        requireOwner(booking, owner);
        requirePending(booking, "Only a pending request can be confirmed");
        booking.setStatus(StayStatus.CONFIRMED);
        booking.setUpdatedAt(ManilaTime.now());
        bookingRepo.save(booking);
        chatNotifications.postStayNotice(booking, "The property confirmed your stay.", booking.getGuest());
    }

    /** The owner turns down a pending request. A reason is required and the property is not penalised. */
    @Transactional
    public void decline(User owner, Long bookingId, String reason) {
        StayBooking booking = locked(bookingId);
        requireOwner(booking, owner);
        requirePending(booking, "Only a pending request can be declined");
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A reason is required");
        }
        cancelBooking(booking, owner, reason.trim());
        chatNotifications.postStayNotice(booking, "The property declined your request: " + reason.trim(),
                booking.getGuest());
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
        chatNotifications.postStayNotice(booking, "Checked in. Enjoy your stay.", booking.getGuest());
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
        completionStep.finish(booking);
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
        chatNotifications.postStayNotice(booking, "The property marked this stay as a no-show.", booking.getGuest());
    }

    /** Completes stays nobody closed 3 days after checkout, one transaction per stay. Returns how many it completed. */
    @Scheduled(fixedDelay = 3_600_000)
    public int autoCompleteDue() {
        LocalDate cutoff = ManilaTime.today().minusDays(AUTO_COMPLETE_DAYS_AFTER_CHECKOUT);
        int completed = 0;
        for (Long id : bookingRepo.findDueForAutoCompleteIds(cutoff)) {
            try {
                if (completionStep.autoComplete(id, AUTO_COMPLETE_DAYS_AFTER_CHECKOUT)) completed++;
            } catch (RuntimeException e) {
                log.error("Auto-complete of stay #{} failed; continuing with the rest", id, e);
            }
        }
        return completed;
    }

    /** Cancels pending requests nobody answered within 24 hours or before check-in. Returns how many it expired. */
    @Scheduled(fixedDelay = 3_600_000)
    public int expirePendingDue() {
        int expired = 0;
        for (Long id : bookingRepo.findExpiredPendingIds(ManilaTime.now().minusHours(24), ManilaTime.today())) {
            try {
                if (completionStep.expirePending(id)) expired++;
            } catch (RuntimeException e) {
                log.error("Expiry of stay request #{} failed; continuing with the rest", id, e);
            }
        }
        return expired;
    }

    /** Admin moderation: cancels the still-upcoming confirmed stays of a property. Checked-in stays stay as they are. */
    @Transactional
    public int cancelFutureForProperty(Property property, String reason) {
        List<StayBooking> future = bookingRepo.findFutureConfirmedByPropertyId(property.getId(), ManilaTime.today());
        for (StayBooking booking : future) {
            cancelBooking(booking, null, reason);
            chatNotifications.postStayNotice(booking, "The property cancelled your stay: " + reason, booking.getGuest());
        }
        return future.size();
    }

    private void cancelBooking(StayBooking booking, User cancelledBy, String reason) {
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

    private static void requirePending(StayBooking booking, String message) {
        if (booking.getStatus() != StayStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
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
