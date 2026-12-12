package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.common.UploadUrl;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import com.kanto_jobs.kanto_jobs.repository.PabiliOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

import static com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.*;

/** Pabili: the rider buys on the client's behalf. Every method checks actor and starting state, then the map. */
@Service
@RequiredArgsConstructor
public class PabiliOrderService {
    private final PabiliOrderRepository orderRepo;
    private final MerchantOrderRepository merchantOrderRepo;
    private final CurrentUser currentUser;
    private final SystemSettingsService settings;
    private final DeliveryFeeCalculator feeCalculator;
    private final PartnerRiderService riders;
    private final CodPolicy codPolicy;
    private final NotificationService notifications;
    private final RiderDispatchNotifier dispatch;

    // ---- client ----

    @Transactional
    public PabiliOrderDTO place(CreatePabiliOrderRequest req) {
        if (!Boolean.TRUE.equals(settings.getOrCreate().getRidersEnabled())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Partner Riders are not available right now");
        }
        User client = currentUser.requireNonAdmin();
        List<String> items = req.getItems() == null ? List.of()
                : req.getItems().stream().filter(s -> s != null && !s.isBlank()).map(String::trim).toList();
        if (items.isEmpty()) throw bad("Add at least one item");
        if (req.getEstimatedBudget() == null || req.getEstimatedBudget() <= 0) throw bad("Enter your estimated budget");
        PinDTO pickup = req.getPickup(), dropoff = req.getDropoff();
        if (pickup == null || dropoff == null) throw bad("Location pin is required");
        if (pickup.getLabel() == null || pickup.getLabel().isBlank()) throw bad("Tell the rider which store to go to");
        GeoUtil.requireValidPin(pickup.getLat(), pickup.getLng(), true);
        GeoUtil.requireValidPin(dropoff.getLat(), dropoff.getLng(), true);
        if (!riders.hasCoverage(pickup.getLat(), pickup.getLng())) throw conflict("No riders serve this area yet");
        DeliveryQuoteDTO quote = feeCalculator.quote(pickup.getLat(), pickup.getLng(), dropoff.getLat(), dropoff.getLng());
        if (req.getPaymentMethod() == RiderPaymentMethod.COD) {
            codPolicy.requireAllowed(client, req.getEstimatedBudget() + quote.getDeliveryFee());
        }
        LocalDateTime now = ManilaTime.now();
        PabiliOrder order = orderRepo.save(PabiliOrder.builder()
                .client(client).items(new java.util.ArrayList<>(items)).estimatedBudget(req.getEstimatedBudget())
                .pickupLat(pickup.getLat()).pickupLng(pickup.getLng()).pickupLabel(pickup.getLabel().trim())
                .dropoffLat(dropoff.getLat()).dropoffLng(dropoff.getLng()).dropoffLabel(dropoff.getLabel())
                .barangay(req.getBarangay().trim()).city(req.getCity().trim()).landmark(req.getLandmark())
                .notes(req.getNotes()).paymentMethod(req.getPaymentMethod())
                .distanceKm(quote.getDistanceKm()).distanceEstimated(quote.isDistanceEstimated())
                .deliveryFee(quote.getDeliveryFee())
                .status(SEARCHING_RIDER).statusChangedAt(now).searchStartedAt(now)
                .build());
        dispatch.dispatch(order);
        return toDto(order, client);
    }

    @Transactional
    public PabiliOrderDTO cancelByClient(Long id) {
        User client = currentUser.requireNonAdmin();
        PabiliOrder o = lock(id);
        if (!o.getClient().getId().equals(client.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the client can cancel this order");
        }
        if (o.getPaymentSubmittedAt() != null) throw conflict("You've already paid. Report the order instead of cancelling");
        move(o, CANCELLED);
        notifyRider(o, client, "Order cancelled", "Pabili #" + o.getId() + " was cancelled by the customer.",
                "pabili-cancelled:" + o.getId());
        return toDto(orderRepo.save(o), client);
    }

    @Transactional
    public PabiliOrderDTO submitPayment(Long id, SubmitPaymentRequest req) {
        User client = currentUser.requireNonAdmin();
        PabiliOrder o = lock(id);
        if (!o.getClient().getId().equals(client.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the client can pay this order");
        }
        // A released order is back in SEARCHING_RIDER with no rider: nothing may attach to it.
        if (o.getStatus() != PENDING_PAYMENT || o.getRider() == null) throw conflict("This order isn't waiting for payment");
        if (o.getPaymentSubmittedAt() != null) throw conflict("Payment was already submitted");
        if (o.getPaymentDeadline() != null && !ManilaTime.now().isBefore(o.getPaymentDeadline())) {
            throw conflict("The payment window has passed");
        }
        UploadUrl.requireUploadUrl(req.getProofUrl(), true);
        o.setReferenceNumber(req.getReferenceNumber().trim());
        o.setProofUrl(req.getProofUrl());
        o.setPaymentSubmittedAt(ManilaTime.now());
        notifyRider(o, client, "Payment submitted", "Check your GCash and confirm payment for pabili #" + o.getId() + ".",
                "pabili-paid:" + o.getId() + ":" + o.getNotReceivedCount());
        return toDto(orderRepo.save(o), client);
    }

    // ---- rider ----

    @Transactional
    public PabiliOrderDTO accept(Long id) {
        User user = currentUser.requireNonAdmin();
        PartnerRider rider = riders.requireActiveRider(user);
        PabiliOrder o = orderRepo.findById(id).orElseThrow(this::notFound);
        if (o.getClient().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can't take your own order");
        }
        SystemSettings s = settings.getOrCreate();
        // shortcut: count-then-claim can let one rider's two simultaneous accepts both pass; a per-rider lock if that matters.
        if (orderRepo.countActiveForRider(rider.getId()) + merchantOrderRepo.countActiveForRider(rider.getId())
                >= s.getRiderMaxActiveOrders()) {
            throw conflict("Finish your current order before taking another");
        }
        boolean cod = o.getPaymentMethod() == RiderPaymentMethod.COD;
        PabiliOrderStatus next = cod ? BUYING : PENDING_PAYMENT;
        OrderTransitions.require(OrderTransitions.PABILI, SEARCHING_RIDER, next);
        LocalDateTime now = ManilaTime.now();
        int won = orderRepo.claim(id, rider, next, cod ? null : now.plusMinutes(s.getPaymentWindowMinutes()), now);
        if (won == 0) throw conflict("Another rider took this");
        PabiliOrder claimed = orderRepo.findById(id).orElseThrow(this::notFound);
        notifyClient(claimed, user, "Rider found", cod
                ? "A rider accepted your pabili. Pay in cash on delivery."
                : "A rider accepted your pabili. Send your payment within " + s.getPaymentWindowMinutes() + " minutes.",
                "pabili-rider:" + id + ":" + now);
        return toDto(claimed, user);
    }

    @Transactional
    public PabiliOrderDTO drop(Long id) {
        User user = currentUser.requireNonAdmin();
        PabiliOrder o = lockRiderOrder(id, user);
        if (o.getStatus() != PENDING_PAYMENT || o.getPaymentSubmittedAt() != null) {
            throw conflict("You can only drop an order before the client pays");
        }
        MerchantOrderRiderReleaser.returnToSearch(o);
        notifyClient(o, user, "Finding a new rider", "Your rider dropped the pabili. We're finding another one.",
                "pabili-dropped:" + id + ":" + o.getStatusChangedAt());
        dispatch.dispatch(o);
        return toDto(orderRepo.save(o), user);
    }

    @Transactional
    public PabiliOrderDTO confirmPayment(Long id) {
        User user = currentUser.requireNonAdmin();
        PabiliOrder o = lockRiderOrder(id, user);
        requirePaymentSubmitted(o);
        move(o, BUYING);
        o.setPaymentConfirmedAt(o.getStatusChangedAt());
        o.setPaymentDeadline(null);
        notifyClient(o, user, "Payment confirmed", "Your rider is buying your items.", "pabili-buying:" + id);
        return toDto(orderRepo.save(o), user);
    }

    @Transactional
    public PabiliOrderDTO notReceived(Long id) {
        User user = currentUser.requireNonAdmin();
        PabiliOrder o = lockRiderOrder(id, user);
        requirePaymentSubmitted(o);
        int count = (o.getNotReceivedCount() == null ? 0 : o.getNotReceivedCount()) + 1;
        o.setNotReceivedCount(count);
        if (count == 1) {
            // The rider stays on the order; the client gets one more try with a fresh window.
            o.setPaymentSubmittedAt(null);
            o.setReferenceNumber(null);
            o.setProofUrl(null);
            o.setPaymentDeadline(ManilaTime.now().plusMinutes(settings.getOrCreate().getPaymentWindowMinutes()));
            notifyClient(o, user, "Payment not received",
                    "Your rider didn't receive the payment. Check your reference and resubmit.", "pabili-notreceived:" + id);
        } else {
            move(o, CANCELLED);
            o.setFlaggedAt(o.getStatusChangedAt());
            o.setFlagReason("PAYMENT_DISPUTE");
            notifyClient(o, user, "Order cancelled", "Payment couldn't be verified, so the order was cancelled. Admin was notified.",
                    "pabili-cancelled:" + id);
        }
        return toDto(orderRepo.save(o), user);
    }

    @Transactional
    public PabiliOrderDTO receipt(Long id, PabiliReceiptRequest req) {
        User user = currentUser.requireNonAdmin();
        PabiliOrder o = lockRiderOrder(id, user);
        if (o.getStatus() != BUYING) throw conflict("This order isn't being bought right now");
        UploadUrl.requireUploadUrl(req.getReceiptUrl(), true);
        Double actual = req.getActualItemTotal();
        if (actual == null || actual <= 0) throw bad("Enter the actual item total");
        if (o.getPaymentMethod() == RiderPaymentMethod.COD) {
            int max = settings.getOrCreate().getCodMaxOrderTotal();
            if (actual + (o.getDeliveryFee() == null ? 0 : o.getDeliveryFee()) > max) throw bad(CodPolicy.capMessage(max));
        }
        move(o, DELIVERING);
        o.setReceiptUrl(req.getReceiptUrl());
        o.setActualItemTotal(actual);
        notifyClient(o, user, "Items bought", "Your rider bought your items and is on the way.", "pabili-delivering:" + id);
        return toDto(orderRepo.save(o), user);
    }

    @Transactional
    public PabiliOrderDTO delivered(Long id) {
        User user = currentUser.requireNonAdmin();
        PabiliOrder o = lockRiderOrder(id, user);
        if (o.getStatus() != DELIVERING) throw conflict("This order isn't out for delivery");
        move(o, DELIVERED);
        o.setDeliveredAt(o.getStatusChangedAt());
        notifyClient(o, user, "Pabili delivered", "Your pabili was delivered.", "pabili-delivered:" + id);
        return toDto(orderRepo.save(o), user);
    }

    // ---- reads ----

    @Transactional(readOnly = true)
    public Page<PabiliOrderDTO> mine(int page, int size) {
        User client = currentUser.requireNonAdmin();
        return orderRepo.findByClientIdOrderByCreatedAtDesc(client.getId(), PageRequest.of(page, Math.min(size, 50)))
                .map(o -> toDto(o, client));
    }

    @Transactional(readOnly = true)
    public PabiliOrderDTO get(Long id) {
        User viewer = currentUser.get();
        PabiliOrder o = orderRepo.findById(id).orElseThrow(this::notFound);
        boolean allowed = viewer.getRole() == Role.ADMIN
                || o.getClient().getId().equals(viewer.getId())
                || (o.getRider() != null && o.getRider().getUser().getId().equals(viewer.getId()));
        if (!allowed) throw notFound();
        return toDto(o, viewer);
    }

    public PabiliOrderDTO toDto(PabiliOrder o, User viewer) {
        User c = o.getClient();
        double fee = o.getDeliveryFee() == null ? 0 : o.getDeliveryFee();
        double budget = o.getEstimatedBudget() == null ? 0 : o.getEstimatedBudget();
        Double actual = o.getActualItemTotal();
        return PabiliOrderDTO.builder()
                .id(o.getId()).clientId(c.getId()).clientName(fullName(c))
                .items(o.getItems() == null ? List.of() : List.copyOf(o.getItems()))
                .estimatedBudget(o.getEstimatedBudget())
                .pickupLat(o.getPickupLat()).pickupLng(o.getPickupLng()).pickupLabel(o.getPickupLabel())
                .dropoffLat(o.getDropoffLat()).dropoffLng(o.getDropoffLng()).dropoffLabel(o.getDropoffLabel())
                .barangay(o.getBarangay()).city(o.getCity()).landmark(o.getLandmark()).notes(o.getNotes())
                .paymentMethod(o.getPaymentMethod()).distanceKm(o.getDistanceKm())
                .distanceEstimated(o.getDistanceEstimated()).deliveryFee(o.getDeliveryFee())
                .totalPayable(budget + fee)
                .rider(riderView(o, viewer))
                .referenceNumber(o.getReferenceNumber()).proofUrl(o.getProofUrl())
                .receiptUrl(o.getReceiptUrl()).actualItemTotal(actual)
                .changeDue(actual == null ? null : Math.max(0, budget - actual))
                .extraDue(actual == null ? null : Math.max(0, actual - budget))
                .status(o.getStatus()).searchStartedAt(o.getSearchStartedAt())
                .riderAcceptedAt(o.getRiderAcceptedAt()).paymentDeadline(o.getPaymentDeadline())
                .paymentSubmittedAt(o.getPaymentSubmittedAt()).paymentConfirmedAt(o.getPaymentConfirmedAt())
                .statusChangedAt(o.getStatusChangedAt()).deliveredAt(o.getDeliveredAt())
                .flaggedAt(o.getFlaggedAt()).flagReason(o.getFlagReason()).notReceivedCount(o.getNotReceivedCount())
                .canReportRider(o.getPaymentSubmittedAt() != null || o.getPaymentMethod() == RiderPaymentMethod.COD)
                .chatThreadId(o.getRider() == null ? null : ChatNotificationService.pabiliThreadId(o.getId()))
                .riderLocation(riderLocation(o, viewer))
                .createdAt(o.getCreatedAt()).updatedAt(o.getUpdatedAt())
                .build();
    }

    private static RiderLocationDTO riderLocation(PabiliOrder o, User viewer) {
        PartnerRider r = o.getRider();
        if (r == null || viewer == null || r.getLastLat() == null || r.getLastLng() == null) return null;
        if (!ACTIVE_WITH_RIDER.contains(o.getStatus())) return null;
        return o.getClient().getId().equals(viewer.getId())
                ? new RiderLocationDTO(r.getLastLat(), r.getLastLng(), r.getLocationUpdatedAt()) : null;
    }

    private static MerchantOrderDTO.RiderView riderView(PabiliOrder o, User viewer) {
        PartnerRider r = o.getRider();
        if (r == null) return null;
        boolean payTo = viewer != null && o.getStatus() == PENDING_PAYMENT && o.getClient().getId().equals(viewer.getId());
        return new MerchantOrderDTO.RiderView(r.getId(), fullName(r.getUser()), r.getUser().getProfileImage(),
                r.getVehicleType(), r.getPlateNumber(),
                payTo ? r.getGcashAccountName() : null, payTo ? r.getGcashNumber() : null, payTo ? r.getGcashQrUrl() : null);
    }

    // ---- helpers ----

    static final java.util.Set<PabiliOrderStatus> ACTIVE_WITH_RIDER = java.util.EnumSet.of(PENDING_PAYMENT, BUYING, DELIVERING);

    private void move(PabiliOrder o, PabiliOrderStatus to) {
        OrderTransitions.require(OrderTransitions.PABILI, o.getStatus(), to);
        o.setStatus(to);
        o.setStatusChangedAt(ManilaTime.now());
    }

    private void requirePaymentSubmitted(PabiliOrder o) {
        if (o.getStatus() != PENDING_PAYMENT || o.getPaymentSubmittedAt() == null) {
            throw conflict("No payment has been submitted for this order");
        }
    }

    private PabiliOrder lock(Long id) { return orderRepo.findByIdForUpdate(id).orElseThrow(this::notFound); }

    private PabiliOrder lockRiderOrder(Long id, User user) {
        PartnerRider rider = riders.requireActiveRider(user);
        PabiliOrder o = lock(id);
        if (o.getRider() == null || !o.getRider().getId().equals(rider.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This isn't your order");
        }
        return o;
    }

    private void notifyClient(PabiliOrder o, User actor, String title, String body, String key) {
        notifications.notify(o.getClient(), actor, NotificationType.ORDER, title, body, "/pabili/" + o.getId(), key);
    }

    private void notifyRider(PabiliOrder o, User actor, String title, String body, String key) {
        if (o.getRider() == null) return;
        notifications.notify(o.getRider().getUser(), actor, NotificationType.ORDER, title, body, "/rider", key);
    }

    private static String fullName(User u) {
        return ((u.getFirstName() == null ? "" : u.getFirstName()) + " " + (u.getLastName() == null ? "" : u.getLastName())).trim();
    }

    private static ResponseStatusException bad(String msg) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg); }

    private static ResponseStatusException conflict(String msg) { return new ResponseStatusException(HttpStatus.CONFLICT, msg); }

    private ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"); }
}
