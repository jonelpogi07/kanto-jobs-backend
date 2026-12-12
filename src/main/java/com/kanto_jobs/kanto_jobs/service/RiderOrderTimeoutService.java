package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.FlaggedRiderOrdersDTO;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import com.kanto_jobs.kanto_jobs.repository.PabiliOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deadline and stale-order sweep for Delivery and Pabili orders. Selection only: transitions reuse the order services'
 * helpers, and every write is a status-guarded UPDATE or runs on a row-locked candidate, so a user acting at the same
 * moment is never overwritten. Each rule is idempotent.
 */
@Service
@RequiredArgsConstructor
public class RiderOrderTimeoutService {
    public static final String RIDER_NOT_CONFIRMING = "RIDER_NOT_CONFIRMING";
    public static final String RIDER_STALE = "RIDER_STALE";

    private final MerchantOrderRepository merchantRepo;
    private final PabiliOrderRepository pabiliRepo;
    private final SystemSettingsService settings;
    private final RiderDispatchNotifier dispatch;
    private final NotificationService notifications;
    private final MerchantOrderService merchantOrders;
    private final PabiliOrderService pabiliOrders;
    private final CurrentUser currentUser;

    /** PENDING_MERCHANT past the store's deadline -> EXPIRED; tells the client and the store. */
    @Transactional
    public int expireMerchantSilent() {
        int n = 0;
        for (MerchantOrder o : merchantRepo.findMerchantSilentForUpdate(ManilaTime.now())) {
            OrderTransitions.require(OrderTransitions.MERCHANT, o.getStatus(), MerchantOrderStatus.EXPIRED);
            o.setStatus(MerchantOrderStatus.EXPIRED);
            o.setStatusChangedAt(ManilaTime.now());
            merchantRepo.save(o);
            String name = o.getMerchant().getName() == null || o.getMerchant().getName().isBlank() ? "The store" : o.getMerchant().getName();
            notifications.notify(o.getClient(), null, NotificationType.ORDER, "Order expired",
                    name + " didn't respond in time, so your order expired.", "/orders/" + o.getId(), "order-expired:" + o.getId());
            notifications.notify(o.getMerchant().getOwner(), null, NotificationType.ORDER, "Order expired",
                    "Order #" + o.getId() + " expired because you didn't respond in time.", "/merchant-orders", "order-expired-store:" + o.getId());
            n++;
        }
        return n;
    }

    /** SEARCHING_RIDER past the search window -> EXPIRED; tells the client. */
    @Transactional
    public int expireNoRider() {
        var cutoff = ManilaTime.now().minusMinutes(settings.getOrCreate().getRiderSearchMinutes());
        int n = 0;
        for (MerchantOrder o : merchantRepo.findNoRiderForUpdate(cutoff)) {
            OrderTransitions.require(OrderTransitions.MERCHANT, o.getStatus(), MerchantOrderStatus.EXPIRED);
            o.setStatus(MerchantOrderStatus.EXPIRED);
            o.setStatusChangedAt(ManilaTime.now());
            merchantRepo.save(o);
            noRider(o.getClient(), "/orders/" + o.getId(), "order-expired:" + o.getId());
            n++;
        }
        for (PabiliOrder o : pabiliRepo.findNoRiderForUpdate(cutoff)) {
            OrderTransitions.require(OrderTransitions.PABILI, o.getStatus(), PabiliOrderStatus.EXPIRED);
            o.setStatus(PabiliOrderStatus.EXPIRED);
            o.setStatusChangedAt(ManilaTime.now());
            pabiliRepo.save(o);
            noRider(o.getClient(), "/pabili/" + o.getId(), "pabili-expired:" + o.getId());
            n++;
        }
        return n;
    }

    private void noRider(User client, String link, String key) {
        notifications.notify(client, null, NotificationType.ORDER, "Order expired",
                "We couldn't find a rider in time, so your order expired.", link, key);
    }

    /** Rider accepted but the client never paid in the window: back to search, rider cleared, riders pushed again. */
    @Transactional
    public int releaseUnpaid() {
        var now = ManilaTime.now();
        int n = 0;
        for (MerchantOrder o : merchantRepo.findUnpaidPastDeadlineForUpdate(now)) {
            PartnerRider rider = o.getRider();
            MerchantOrderRiderReleaser.returnToSearch(o);
            dispatch.dispatch(merchantRepo.save(o));
            released(o.getClient(), rider, "order-released:merchant:" + o.getId() + ":" + o.getStatusChangedAt(), "/orders/" + o.getId());
            n++;
        }
        for (PabiliOrder o : pabiliRepo.findUnpaidPastDeadlineForUpdate(now)) {
            PartnerRider rider = o.getRider();
            MerchantOrderRiderReleaser.returnToSearch(o);
            dispatch.dispatch(pabiliRepo.save(o));
            released(o.getClient(), rider, "order-released:pabili:" + o.getId() + ":" + o.getStatusChangedAt(), "/pabili/" + o.getId());
            n++;
        }
        return n;
    }

    /** No rider after the exclusive head start: push the wider ring once. */
    @Transactional
    public int widenRing() {
        var now = ManilaTime.now();
        SystemSettings s = settings.getOrCreate();
        var cutoff = now.minusMinutes(s.getRiderDispatchExclusiveMinutes());
        int n = 0;
        for (MerchantOrder o : merchantRepo.findRingDueForUpdate(cutoff)) {
            dispatch.dispatchRing(o, s.getRiderDispatchRadiusKm());
            o.setRingWidenedAt(now);
            merchantRepo.save(o);
            n++;
        }
        for (PabiliOrder o : pabiliRepo.findRingDueForUpdate(cutoff)) {
            dispatch.dispatchRing(o, s.getRiderDispatchRadiusKm());
            o.setRingWidenedAt(now);
            pabiliRepo.save(o);
            n++;
        }
        return n;
    }

    /** Client says they paid, the rider hasn't confirmed or reported "not received": flag for admin. Never auto-confirms. */
    @Transactional
    public int flagUnconfirmed() {
        var now = ManilaTime.now();
        var cutoff = now.minusMinutes(settings.getOrCreate().getRiderConfirmMinutes());
        return merchantRepo.flagUnconfirmed(cutoff, now, RIDER_NOT_CONFIRMING)
                + pabiliRepo.flagUnconfirmed(cutoff, now, RIDER_NOT_CONFIRMING);
    }

    /** Paid (or COD) and in flight with no status change for too long. */
    @Transactional
    public int flagStale() {
        var now = ManilaTime.now();
        var cutoff = now.minusHours(settings.getOrCreate().getRiderStaleHours());
        return merchantRepo.flagStale(cutoff, now, RIDER_STALE) + pabiliRepo.flagStale(cutoff, now, RIDER_STALE);
    }

    @Transactional(readOnly = true)
    public FlaggedRiderOrdersDTO flagged() {
        User admin = currentUser.get();
        return new FlaggedRiderOrdersDTO(
                merchantRepo.findTop100ByFlaggedAtIsNotNullOrderByFlaggedAtDesc().stream().map(o -> merchantOrders.toDto(o, admin)).toList(),
                pabiliRepo.findTop100ByFlaggedAtIsNotNullOrderByFlaggedAtDesc().stream().map(o -> pabiliOrders.toDto(o, admin)).toList());
    }

    private void released(User client, PartnerRider rider, String key, String link) {
        notifications.notify(client, null, NotificationType.ORDER, "Finding a new rider",
                "Your payment window passed, so we're finding another rider.", link, key + ":client");
        if (rider != null) {
            notifications.notify(rider.getUser(), null, NotificationType.ORDER, "Order released",
                    "The customer didn't pay in time, so the order went back to the pool.", "/rider", key + ":rider");
        }
    }
}
