package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.MerchantOrder;
import com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus;
import com.kanto_jobs.kanto_jobs.domain.PabiliOrder;
import com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import com.kanto_jobs.kanto_jobs.repository.PabiliOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Releases both order types (Delivery and Pabili). Kept apart from MerchantOrderService: PartnerRiderService needs this, and the service needs PartnerRiderService. */
@Component
@RequiredArgsConstructor
class MerchantOrderRiderReleaser implements RiderOrderReleaser {
    private final MerchantOrderRepository orderRepo;
    private final PabiliOrderRepository pabiliRepo;
    private final RiderDispatchNotifier dispatch;

    @Override
    @Transactional
    public void releasePrePayment(Long riderId) {
        // The locked query only returns orders still unpaid once their row locks are held, so no re-read is needed.
        for (MerchantOrder o : orderRepo.findByRiderIdAndStatusAndPaymentSubmittedAtIsNull(
                riderId, MerchantOrderStatus.PENDING_PAYMENT)) {
            returnToSearch(o);
            dispatch.dispatch(orderRepo.save(o));
        }
        for (PabiliOrder o : pabiliRepo.findByRiderIdAndStatusAndPaymentSubmittedAtIsNull(
                riderId, PabiliOrderStatus.PENDING_PAYMENT)) {
            returnToSearch(o);
            dispatch.dispatch(pabiliRepo.save(o));
        }
    }

    static void returnToSearch(PabiliOrder o) {
        OrderTransitions.require(OrderTransitions.PABILI, o.getStatus(), PabiliOrderStatus.SEARCHING_RIDER);
        var now = ManilaTime.now();
        o.setStatus(PabiliOrderStatus.SEARCHING_RIDER);
        o.setRider(null);
        o.setRiderAcceptedAt(null);
        o.setPaymentDeadline(null);
        o.setSearchStartedAt(now);
        o.setRingWidenedAt(null);
        o.setStatusChangedAt(now);
    }

    /** Back to the dispatch pool: no rider, no payment clock, fresh search window. */
    static void returnToSearch(MerchantOrder o) {
        OrderTransitions.require(OrderTransitions.MERCHANT, o.getStatus(), MerchantOrderStatus.SEARCHING_RIDER);
        var now = ManilaTime.now();
        o.setStatus(MerchantOrderStatus.SEARCHING_RIDER);
        o.setRider(null);
        o.setRiderAcceptedAt(null);
        o.setPaymentDeadline(null);
        o.setSearchStartedAt(now);
        o.setRingWidenedAt(null);
        o.setStatusChangedAt(now);
    }
}
