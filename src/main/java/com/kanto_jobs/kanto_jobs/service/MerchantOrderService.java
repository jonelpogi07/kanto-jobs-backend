package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.common.UploadUrl;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MerchantOrderService {
    private static final double MAX_GIG_AMOUNT = 1_000_000;
    private static final List<MerchantOrderStatus> REUSABLE_REF_STATUSES =
            List.of(MerchantOrderStatus.CANCELLED, MerchantOrderStatus.EXPIRED);

    private final MerchantOrderRepository orderRepo;
    private final MerchantRepository merchantRepo;
    private final GigcoinTopupRequestRepository topupRepo;
    private final JobPostRepository jobRepo;
    private final ReportRepository reportRepo;
    private final CurrentUser currentUser;
    private final SystemSettingsService settings;
    private final TricycleDispatchService dispatchService;
    private final MerchantOrderGigFactory gigFactory;
    private final ApplicationRepository applicationRepo;
    private final JobCompletionService jobCompletionService;
    private final NotificationService notifications;
    private final org.springframework.context.ApplicationEventPublisher publisher;
    private final BlockService blockService;

    @Transactional
    public MerchantOrderDTO place(CreateMerchantOrderRequest req) {
        if (!settings.isMerchantsEnabled()) {
            throw conflict("Merchant gigs are currently disabled");
        }
        if (!settings.isTricycleEnabled()) {
            throw conflict("Tricycle delivery is currently disabled");
        }
        Merchant merchant = merchantRepo.findWithProductsById(req.getMerchantId()).orElseThrow();
        requireOrderable(merchant);
        if (blank(merchant.getGcashAccountName()) || blank(merchant.getGcashMobileNumber()) || blank(merchant.getGcashQrUrl())) {
            throw conflict("This store can't take orders yet");
        }
        User client = currentUser.requireNonAdmin();
        if (merchant.getOwner().getId().equals(client.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot order from your own store");
        }
        if (blockService.isBlocked(client.getId(), merchant.getOwner().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot do this with a user you blocked, or who blocked you");
        }
        Map<Long, MerchantProduct> productsById = merchant.getProducts().stream()
                .collect(Collectors.toMap(MerchantProduct::getId, p -> p));
        Set<Long> selectedIds = new HashSet<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();
        for (CreateOrderItemRequest item : req.getItems()) {
            if (!selectedIds.add(item.getProductId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each product may only appear once");
            }
            MerchantProduct product = productsById.get(item.getProductId());
            if (product == null || !Boolean.TRUE.equals(product.getInStock())) {
                throw conflict("A selected product is unavailable");
            }
            subtotal = subtotal.add(BigDecimal.valueOf(product.getPrice()).multiply(BigDecimal.valueOf(item.getQuantity())));
            items.add(new OrderItem(product.getId(), product.getName(), item.getQuantity(), product.getPrice(), item.getNotes()));
        }
        double itemSubtotal = subtotal.setScale(2, RoundingMode.HALF_UP).doubleValue();
        requireValidAmount(req.getAmount());
        requireValidSchedule(req.getTiming(), req.getScheduledAt());
        GeoUtil.requireValidPin(req.getDropoff().getLat(), req.getDropoff().getLng(), true);
        if (!dispatchService.hasCoverage(merchant.getLat(), merchant.getLng())) {
            throw conflict("No TODA serves this area yet");
        }
        UploadUrl.requireUploadUrl(req.getProofUrl(), true);
        String ref = req.getReferenceNumber().trim();
        if (orderRepo.existsByReferenceNumberAndStatusNotIn(ref, REUSABLE_REF_STATUSES)
                || topupRepo.existsByReferenceNumberAndStatusIn(ref, List.of(TopupStatus.PENDING, TopupStatus.APPROVED))) {
            throw conflict("Reference number \"" + ref + "\" is already used");
        }
        int percent = merchant.getCompletionFeePercent() == null ? 10 : merchant.getCompletionFeePercent();
        int fee = (int) Math.ceil(itemSubtotal * percent / 100.0);
        int balance = merchant.getOwner().getGigCoins() == null ? 0 : merchant.getOwner().getGigCoins();
        if (fee + orderRepo.sumOpenFees(merchant.getId()) > balance) {
            throw conflict("This store can't take orders right now");
        }
        MerchantOrder order = orderRepo.save(MerchantOrder.builder()
                .merchant(merchant).client(client).items(items)
                .itemSubtotal(itemSubtotal).feePercent(percent).feeGigCoins(fee)
                .barangay(req.getBarangay().trim()).city(req.getCity().trim()).landmark(req.getLandmark())
                .dropoffLat(req.getDropoff().getLat()).dropoffLng(req.getDropoff().getLng())
                .dropoffLabel(req.getDropoff().getLabel())
                .timing(req.getTiming()).scheduledAt(req.getScheduledAt()).estimatedDuration(req.getEstimatedDuration())
                .riderFee(req.getAmount()).isNegotiable(Boolean.TRUE.equals(req.getIsNegotiable()))
                .riderFeePaymentMethods(new ArrayList<>(req.getPaymentMethods()))
                .referenceNumber(ref).proofUrl(req.getProofUrl()).clientGcashNumber(req.getClientGcashNumber().trim())
                .status(MerchantOrderStatus.PENDING_PAYMENT)
                .build());
        // The order only shows in the merchant's list once an admin confirms the payment.
        notifyMerchant(order, client, NotificationType.ORDER, "New order",
                "A new order was placed at " + merchant.getName() + ". It will show in your orders once the payment is confirmed.",
                "order-placed:" + order.getId());
        return toDto(order, client);
    }

    @Transactional(readOnly = true)
    public Page<MerchantOrderDTO> mine(int page, int size) {
        User client = currentUser.requireNonAdmin();
        return orderRepo.findByClientIdOrderByCreatedAtDesc(client.getId(), PageRequest.of(page, Math.min(size, 50)))
                .map(o -> toDto(o, client));
    }

    @Transactional(readOnly = true)
    public MerchantOrderDTO get(Long id) {
        User viewer = currentUser.get();
        MerchantOrder o = orderRepo.findById(id).orElseThrow(this::notFound);
        boolean allowed = viewer.getRole() == Role.ADMIN
                || o.getClient().getId().equals(viewer.getId())
                || o.getMerchant().getOwner().getId().equals(viewer.getId());
        if (!allowed) throw notFound();
        return toDto(o, viewer);
    }

    @Transactional
    public MerchantOrderDTO cancelByClient(Long id) {
        User client = currentUser.requireNonAdmin();
        MerchantOrder o = orderRepo.findByIdForUpdate(id).orElseThrow(this::notFound);
        if (!o.getClient().getId().equals(client.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the client can cancel this order");
        }
        MerchantOrderStatus s = o.getStatus();
        if (s != MerchantOrderStatus.PENDING_PAYMENT && s != MerchantOrderStatus.AWAITING_MERCHANT
                && s != MerchantOrderStatus.FINDING_RIDER) {
            throw conflict("A rider is already hired; contact admin");
        }
        if (s == MerchantOrderStatus.FINDING_RIDER && o.getGigId() != null) {
            JobPost gig = jobRepo.findByIdForUpdate(o.getGigId()).orElseThrow();
            if (gig.getStatus() != JobStatus.OPEN) throw conflict("A rider is already hired; contact admin");
            cancelOpenGig(gig);
        }
        if (o.getPaymentReviewedAt() != null) o.setRefundStatus(OrderRefundStatus.OWED);
        o.setStatus(MerchantOrderStatus.CANCELLED);
        notifyMerchant(o, client, NotificationType.ORDER, "Order cancelled",
                "Order #" + o.getId() + " was cancelled by the customer.", "order-cancelled:" + o.getId());
        return toDto(orderRepo.save(o), client);
    }

    @Transactional
    public ReportDTO report(Long id, ReportMerchantOrderRequest req) {
        User client = currentUser.requireNonAdmin();
        MerchantOrder o = orderRepo.findById(id).orElseThrow(this::notFound);
        if (!o.getClient().getId().equals(client.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the client can report this order");
        }
        if (o.getPaymentReviewedAt() == null) {
            throw conflict("You can report a store after your payment is confirmed");
        }
        JobPost job = o.getGigId() == null ? null : jobRepo.findById(o.getGigId()).orElse(null);
        Report r = reportRepo.save(Report.builder()
                .reporter(client).targetUser(o.getMerchant().getOwner()).job(job)
                .reason(req.getReason().trim()).type(ReportType.GIG_REPORT)
                .status(ReportStatus.PENDING).reportedAt(ManilaTime.now())
                .appealDeadline(ManilaTime.now().plusHours(24)).build());
        ReportDTO d = new ReportDTO();
        d.setId(r.getId());
        d.setReporterId(client.getId());
        d.setTargetUserId(o.getMerchant().getOwner().getId());
        d.setJobId(job == null ? null : job.getId());
        d.setReason(r.getReason());
        d.setStatus(r.getStatus());
        d.setReportedAt(r.getReportedAt());
        d.setAppealDeadline(r.getAppealDeadline());
        d.setRefunded(false);
        return d;
    }

    // ---- merchant ----

    @Transactional
    public MerchantOrderDTO accept(Long id) {
        MerchantOrder o = lockOwned(id);
        requireStatus(o, MerchantOrderStatus.AWAITING_MERCHANT);
        if (o.getMerchantDeadline() == null || !ManilaTime.now().isBefore(o.getMerchantDeadline())) {
            throw conflict("This order has expired");
        }
        JobPost gig = gigFactory.createAndDispatch(o);
        publisher.publishEvent(new GigPostedEvent(gig.getId()));
        o.setGigId(gig.getId());
        o.setStatus(MerchantOrderStatus.FINDING_RIDER);
        o.setRiderDeadline(ManilaTime.now().plusHours(2));
        notifyClient(o, owner(o), NotificationType.ORDER, "Order accepted",
                merchantName(o) + " accepted your order. We're finding a rider.", "order-finding_rider:" + o.getId());
        return toDto(orderRepo.save(o), currentUser.get());
    }

    @Transactional
    public MerchantOrderDTO decline(Long id, String reason) {
        MerchantOrder o = lockOwned(id);
        requireStatus(o, MerchantOrderStatus.AWAITING_MERCHANT);
        o.setDeclineReason(reason.trim());
        o.setRefundStatus(OrderRefundStatus.OWED);
        o.setStatus(MerchantOrderStatus.CANCELLED);
        notifyClient(o, owner(o), NotificationType.ORDER, "Order declined",
                merchantName(o) + " declined your order: " + o.getDeclineReason() + ". Your payment will be refunded.",
                "order-cancelled:" + o.getId());
        return toDto(orderRepo.save(o), currentUser.get());
    }

    @Transactional
    public MerchantOrderDTO markPreparing(Long id) {
        MerchantOrder o = lockOwned(id);
        requireStatus(o, MerchantOrderStatus.RIDER_ACCEPTED);
        o.setStatus(MerchantOrderStatus.PREPARING);
        // Gig id in the key: a rider quit can send the order through preparing again.
        notifyClient(o, owner(o), NotificationType.ORDER, "Order being prepared",
                merchantName(o) + " is preparing your order.", "order-preparing:" + o.getId() + ":" + o.getGigId());
        return toDto(orderRepo.save(o), currentUser.get());
    }

    @Transactional(readOnly = true)
    public Page<MerchantOrderDTO> merchantOrders(int page, int size) {
        User owner = currentUser.requireNonAdmin();
        Merchant m = merchantRepo.findByOwnerId(owner.getId()).orElse(null);
        if (m == null) return Page.empty();
        return orderRepo.findByMerchantIdAndStatusNotOrderByCreatedAtDesc(
                m.getId(), MerchantOrderStatus.PENDING_PAYMENT, PageRequest.of(page, Math.min(size, 50)))
            .map(o -> toDto(o, owner));
    }

    private MerchantOrder lockOwned(Long id) {
        User caller = currentUser.requireNonAdmin();
        MerchantOrder o = lock(id);
        if (!o.getMerchant().getOwner().getId().equals(caller.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the store owner can do this");
        }
        return o;
    }

    // ---- rider side ----

    @Transactional
    public MerchantOrderDTO markPickedUp(Long orderId) {
        User caller = currentUser.requireNonAdmin();
        MerchantOrder o = lock(orderId);
        JobPost gig = o.getGigId() == null ? null : jobRepo.findById(o.getGigId()).orElse(null);
        boolean hiredRider = gig != null && gig.getAcceptedApplicationId() != null
            && applicationRepo.findById(gig.getAcceptedApplicationId())
                .map(a -> a.getApplicant().getId().equals(caller.getId())).orElse(false);
        if (!hiredRider) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the hired rider can do this");
        requireStatus(o, MerchantOrderStatus.PREPARING);
        o.setStatus(MerchantOrderStatus.OUT_FOR_DELIVERY);
        o.setOutForDeliveryAt(ManilaTime.now());
        notifyClient(o, caller, NotificationType.ORDER, "Order on the way",
                "Your rider picked up your order from " + merchantName(o) + ".", "order-out_for_delivery:" + o.getId());
        return toDto(orderRepo.save(o), caller);
    }

    /** Called when the order's gig completes (rider Delivered, client confirm, or auto-complete). */
    @Transactional
    public void onDelivered(JobPost job, User actor) {
        if (job.getMerchantOrderId() == null) return;
        MerchantOrder o = lock(job.getMerchantOrderId());
        MerchantOrderStatus s = o.getStatus();
        if (s != MerchantOrderStatus.OUT_FOR_DELIVERY && s != MerchantOrderStatus.PREPARING
                && s != MerchantOrderStatus.RIDER_ACCEPTED) return;
        o.setStatus(MerchantOrderStatus.DELIVERED);
        o.setPayoutStatus(OrderPayoutStatus.AWAITING_PAYOUT);
        notifyClient(o, actor, NotificationType.ORDER, "Order delivered",
                "Your order from " + merchantName(o) + " was delivered.", "order-delivered:" + o.getId());
        orderRepo.save(o);
    }

    // ---- gig hooks (no-ops for legacy gigs without an order) ----

    @Transactional
    public void onRiderHired(JobPost job, User actor) {
        if (job.getMerchantOrderId() == null) return;
        MerchantOrder o = lock(job.getMerchantOrderId());
        if (o.getStatus() != MerchantOrderStatus.FINDING_RIDER) return;
        o.setStatus(MerchantOrderStatus.RIDER_ACCEPTED);
        o.setRiderDeadline(null);
        // Gig id in the key: after a rider quit, the next hire is a new event.
        String key = "order-rider_accepted:" + o.getId() + ":" + job.getId();
        notifyClient(o, actor, NotificationType.ORDER, "Rider found",
                "A rider accepted the delivery of your order from " + merchantName(o) + ".", key);
        notifyMerchant(o, null, NotificationType.ORDER, "Rider found",
                "A rider accepted order #" + o.getId() + ". You can start preparing it.", key);
        orderRepo.save(o);
    }

    @Transactional
    public void onRiderQuit(JobPost oldJob) {
        if (oldJob.getMerchantOrderId() == null) return;
        MerchantOrder o = lock(oldJob.getMerchantOrderId());
        MerchantOrderStatus s = o.getStatus();
        if ((s != MerchantOrderStatus.RIDER_ACCEPTED && s != MerchantOrderStatus.PREPARING)
                || !oldJob.getId().equals(o.getGigId())) return;
        boolean wasPreparing = s == MerchantOrderStatus.PREPARING;
        if (wasPreparing) o.setPreparedBeforeRiderQuit(true);
        try {
            JobPost fresh = gigFactory.createAndDispatch(o);
            o.setGigId(fresh.getId());
            o.setStatus(MerchantOrderStatus.FINDING_RIDER);
            o.setRiderDeadline(ManilaTime.now().plusHours(2));
            String key = "order-rider-quit:" + o.getId() + ":" + oldJob.getId();
            notifyClient(o, null, NotificationType.ORDER, "Finding a new rider",
                    "Your rider cancelled. We're finding a new rider for your order from " + merchantName(o) + ".", key);
            notifyMerchant(o, null, NotificationType.ORDER, "Finding a new rider",
                    "The rider for order #" + o.getId() + " cancelled. We're finding a new one.", key);
        } catch (ResponseStatusException e) {
            // Coverage lost: the rider's cancel must still go through, so the order expires instead.
            expire(o);
        }
        orderRepo.save(o);
    }

    @Transactional
    public void onDispatchExhausted(JobPost job) {
        if (job.getMerchantOrderId() == null) return;
        MerchantOrder o = lock(job.getMerchantOrderId());
        if (o.getStatus() != MerchantOrderStatus.FINDING_RIDER || !job.getId().equals(o.getGigId())) return;
        expire(o);
        orderRepo.save(o);
    }

    /** Expires the order; the refund is owed unless food was already prepared (admin then decides). */
    void expire(MerchantOrder o) {
        o.setStatus(MerchantOrderStatus.EXPIRED);
        if (!Boolean.TRUE.equals(o.getPreparedBeforeRiderQuit())) o.setRefundStatus(OrderRefundStatus.OWED);
        notifyExpired(o, "we couldn't find a rider");
    }

    private void notifyExpired(MerchantOrder o, String why) {
        notifyClient(o, null, NotificationType.ORDER, "Order expired",
                "Your order from " + merchantName(o) + " expired because " + why + ".", "order-expired:" + o.getId());
    }

    // ---- timers (each runs in its own transaction, re-checks under the row lock) ----

    @Transactional
    public void expireIfMerchantSilent(Long id) {
        MerchantOrder o = lock(id);
        if (o.getStatus() != MerchantOrderStatus.AWAITING_MERCHANT
                || o.getMerchantDeadline() == null || !o.getMerchantDeadline().isBefore(ManilaTime.now())) return;
        o.setStatus(MerchantOrderStatus.EXPIRED);
        o.setRefundStatus(OrderRefundStatus.OWED);
        notifyExpired(o, "the store did not respond in time. Your payment will be refunded");
        orderRepo.save(o);
    }

    @Transactional
    public void expireIfNoRiderHired(Long id) {
        MerchantOrder o = lock(id);
        if (o.getStatus() != MerchantOrderStatus.FINDING_RIDER
                || o.getRiderDeadline() == null || !o.getRiderDeadline().isBefore(ManilaTime.now())) return;
        if (o.getGigId() != null) {
            JobPost gig = jobRepo.findByIdForUpdate(o.getGigId()).orElse(null);
            if (gig != null && gig.getStatus() == JobStatus.OPEN) cancelOpenGig(gig);
        }
        expire(o);
        orderRepo.save(o);
    }

    @Transactional
    public void autoCompleteIfStale(Long id) {
        MerchantOrder o = lock(id);
        if (o.getStatus() != MerchantOrderStatus.OUT_FOR_DELIVERY || o.getGigId() == null
                || o.getOutForDeliveryAt() == null
                || !o.getOutForDeliveryAt().isBefore(ManilaTime.now().minusHours(24))) return;
        if (reportRepo.existsByJobIdAndStatus(o.getGigId(), ReportStatus.PENDING)) return;
        JobPost gig = jobRepo.findByIdForUpdate(o.getGigId()).orElse(null);
        if (gig != null) jobCompletionService.complete(gig, null);
    }

    // ---- admin ----

    @Transactional
    public MerchantOrderDTO confirmPayment(Long id) {
        MerchantOrder o = lock(id);
        requireStatus(o, MerchantOrderStatus.PENDING_PAYMENT);
        // Re-check on confirm: a closed store or lost coverage must not take a paid order.
        requireOrderable(o.getMerchant());
        if (!dispatchService.hasCoverage(o.getMerchant().getLat(), o.getMerchant().getLng())) {
            throw conflict("No TODA serves this area yet");
        }
        o.setPaymentReviewedBy(currentUser.get().getId());
        o.setPaymentReviewedAt(ManilaTime.now());
        o.setStatus(MerchantOrderStatus.AWAITING_MERCHANT);
        o.setMerchantDeadline(ManilaTime.now().plusHours(1));
        String key = "order-awaiting_merchant:" + o.getId();
        notifyClient(o, null, NotificationType.ORDER, "Payment confirmed",
                "Your payment was confirmed. Waiting for " + merchantName(o) + " to accept your order.", key);
        notifyMerchant(o, null, NotificationType.ORDER, "New order to accept",
                "Order #" + o.getId() + " is paid. Accept or decline it within 1 hour.", key);
        return adminDto(orderRepo.save(o));
    }

    @Transactional
    public MerchantOrderDTO rejectPayment(Long id, String adminNote) {
        MerchantOrder o = lock(id);
        requireStatus(o, MerchantOrderStatus.PENDING_PAYMENT);
        o.setPaymentReviewedBy(currentUser.get().getId());
        o.setPaymentReviewedAt(ManilaTime.now());
        o.setAdminNote(adminNote);
        o.setStatus(MerchantOrderStatus.CANCELLED);
        notifyClient(o, null, NotificationType.ORDER, "Payment not confirmed",
                "We couldn't confirm your payment for your order from " + merchantName(o) + "."
                        + (blank(adminNote) ? "" : " Note: " + adminNote.trim()),
                "order-cancelled:" + o.getId());
        return adminDto(orderRepo.save(o));
    }

    @Transactional
    public MerchantOrderDTO markRefundOwed(Long id) {
        MerchantOrder o = lock(id);
        if ((o.getStatus() != MerchantOrderStatus.CANCELLED && o.getStatus() != MerchantOrderStatus.EXPIRED)
                || o.getRefundStatus() != OrderRefundStatus.NONE) {
            throw conflict("A refund can only be marked owed on a cancelled or expired order with no refund yet");
        }
        o.setRefundStatus(OrderRefundStatus.OWED);
        return adminDto(orderRepo.save(o));
    }

    @Transactional
    public MerchantOrderDTO markRefunded(Long id, String reference) {
        MerchantOrder o = lock(id);
        if (o.getRefundStatus() != OrderRefundStatus.OWED) throw conflict("No refund is owed on this order");
        o.setRefundStatus(OrderRefundStatus.REFUNDED);
        o.setRefundReference(reference.trim());
        o.setRefundedAt(ManilaTime.now());
        notifyClient(o, null, NotificationType.WALLET, "Order refunded",
                "Your payment for your order from " + merchantName(o) + " was refunded (ref " + o.getRefundReference() + ").",
                "order-refunded:" + o.getId());
        return adminDto(orderRepo.save(o));
    }

    @Transactional
    public MerchantOrderDTO markPaidOut(Long id, String reference) {
        MerchantOrder o = lock(id);
        if (o.getPayoutStatus() != OrderPayoutStatus.AWAITING_PAYOUT) throw conflict("No payout is due on this order");
        o.setPayoutStatus(OrderPayoutStatus.PAID_TO_MERCHANT);
        o.setPayoutReference(reference.trim());
        o.setPaidOutAt(ManilaTime.now());
        o.setPaidOutBy(currentUser.get().getId());
        notifyMerchant(o, null, NotificationType.WALLET, "Payout sent",
                "The payout for order #" + o.getId() + " was sent (ref " + o.getPayoutReference() + ").",
                "order-paid-out:" + o.getId());
        return adminDto(orderRepo.save(o));
    }

    @Transactional
    public MerchantOrderDTO markPayoutDue(Long id) {
        MerchantOrder o = lock(id);
        if (o.getStatus() != MerchantOrderStatus.EXPIRED || o.getPayoutStatus() != OrderPayoutStatus.NOT_DUE) {
            throw conflict("A payout can only be marked due on an expired order");
        }
        o.setPayoutStatus(OrderPayoutStatus.AWAITING_PAYOUT);
        return adminDto(orderRepo.save(o));
    }

    @Transactional(readOnly = true)
    public Page<MerchantOrderDTO> adminQueue(String queue, int page, int size) {
        User admin = currentUser.get();
        PageRequest p = PageRequest.of(page, size);
        Page<MerchantOrder> result = switch (queue == null ? "all" : queue) {
            case "payments" -> orderRepo.findByStatusOrderByCreatedAtAsc(MerchantOrderStatus.PENDING_PAYMENT, p);
            case "refunds" -> orderRepo.findByRefundStatusOrderByUpdatedAtAsc(OrderRefundStatus.OWED, p);
            case "payouts" -> orderRepo.findByPayoutStatusOrderByUpdatedAtAsc(OrderPayoutStatus.AWAITING_PAYOUT, p);
            case "all" -> orderRepo.findAll(PageRequest.of(page, size, org.springframework.data.domain.Sort.by(
                    org.springframework.data.domain.Sort.Order.desc("createdAt"))));
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown queue");
        };
        return result.map(o -> toDto(o, admin));
    }

    private void notifyClient(MerchantOrder o, User actor, NotificationType type, String title, String body, String key) {
        notifications.notify(o.getClient(), actor, type, title, body, "/orders/" + o.getId(), key);
    }

    private void notifyMerchant(MerchantOrder o, User actor, NotificationType type, String title, String body, String key) {
        notifications.notify(owner(o), actor, type, title, body, "/merchant-orders", key);
    }

    private static User owner(MerchantOrder o) { return o.getMerchant() == null ? null : o.getMerchant().getOwner(); }

    private static String merchantName(MerchantOrder o) {
        return o.getMerchant() == null || blank(o.getMerchant().getName()) ? "the store" : o.getMerchant().getName();
    }

    private MerchantOrderDTO adminDto(MerchantOrder o) { return toDto(o, currentUser.get()); }

    private MerchantOrder lock(Long id) { return orderRepo.findByIdForUpdate(id).orElseThrow(this::notFound); }

    private static void requireStatus(MerchantOrder o, MerchantOrderStatus expected) {
        if (o.getStatus() != expected) throw conflict("Order is " + o.getStatus() + ", not " + expected);
    }

    public MerchantOrderDTO toDto(MerchantOrder o, User viewer) {
        Merchant m = o.getMerchant();
        boolean seesGcash = viewer != null
                && (viewer.getRole() == Role.ADMIN || m.getOwner().getId().equals(viewer.getId()));
        User c = o.getClient();
        String clientName = ((c.getFirstName() == null ? "" : c.getFirstName()) + " "
                + (c.getLastName() == null ? "" : c.getLastName())).trim();
        return MerchantOrderDTO.builder()
                .id(o.getId()).merchantId(m.getId()).merchantName(m.getName())
                .merchantPrepTimeMin(m.getPrepTimeMin()).merchantPrepTimeMax(m.getPrepTimeMax())
                .clientId(c.getId()).clientName(clientName)
                .items(o.getItems() == null ? List.of() : new ArrayList<>(o.getItems()))
                .itemSubtotal(o.getItemSubtotal()).feePercent(o.getFeePercent()).feeGigCoins(o.getFeeGigCoins())
                .riderFee(o.getRiderFee())
                .dropoffLabel(o.getDropoffLabel()).barangay(o.getBarangay()).city(o.getCity()).landmark(o.getLandmark())
                .referenceNumber(o.getReferenceNumber()).proofUrl(o.getProofUrl()).clientGcashNumber(o.getClientGcashNumber())
                .status(o.getStatus()).declineReason(o.getDeclineReason()).adminNote(o.getAdminNote())
                .merchantDeadline(o.getMerchantDeadline()).riderDeadline(o.getRiderDeadline())
                .gigId(o.getGigId()).preparedBeforeRiderQuit(o.getPreparedBeforeRiderQuit())
                .refundStatus(o.getRefundStatus()).refundReference(o.getRefundReference()).refundedAt(o.getRefundedAt())
                .payoutStatus(o.getPayoutStatus()).payoutReference(o.getPayoutReference()).paidOutAt(o.getPaidOutAt())
                .merchantGcashAccountName(seesGcash ? m.getGcashAccountName() : null)
                .merchantGcashMobileNumber(seesGcash ? m.getGcashMobileNumber() : null)
                .merchantGcashQrUrl(seesGcash ? m.getGcashQrUrl() : null)
                .createdAt(o.getCreatedAt()).updatedAt(o.getUpdatedAt())
                .build();
    }

    /** Same state the dispatch sweep leaves an exhausted gig in. */
    void cancelOpenGig(JobPost gig) {
        gig.setStatus(JobStatus.CANCELLED);
        gig.setDispatchStage(DispatchStage.EXHAUSTED);
        gig.setDispatchExpiresAt(null);
        gig.setUpdatedAt(ManilaTime.now());
        jobRepo.save(gig);
    }

    void requireOrderable(Merchant merchant) {
        if (!Boolean.TRUE.equals(merchant.getIsVerified()) || !Boolean.TRUE.equals(merchant.getIsActive())) {
            throw conflict("This merchant is not currently approved for orders");
        }
        if (!Boolean.TRUE.equals(merchant.getIsOpen())) throw conflict("This merchant is currently closed");
        if (merchant.getLat() == null || merchant.getLng() == null) {
            throw conflict("This store hasn't set its location yet");
        }
    }

    private void requireValidAmount(Double amount) {
        int min = settings.getMinGigRate();
        if (amount == null || !Double.isFinite(amount) || amount < min) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The minimum gig rate is " + min);
        }
        if (amount > MAX_GIG_AMOUNT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be at most ₱1,000,000");
        }
    }

    private static void requireValidSchedule(JobTiming timing, java.time.LocalDateTime scheduledAt) {
        if (timing != JobTiming.SCHEDULED) return;
        if (scheduledAt == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pick a date and time.");
        if (scheduledAt.isBefore(ManilaTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot schedule a gig in the past.");
        }
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    private static ResponseStatusException conflict(String msg) { return new ResponseStatusException(HttpStatus.CONFLICT, msg); }

    private ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"); }
}
