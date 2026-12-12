package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.MerchantOrder;
import com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Kept apart from MerchantOrderService: PartnerRiderService needs this, and the service needs PartnerRiderService. */
@Component
@RequiredArgsConstructor
class MerchantOrderRiderReleaser implements RiderOrderReleaser {
    private final MerchantOrderRepository orderRepo;

    @Override
    @Transactional
    public void releasePrePayment(Long riderId) {
        for (MerchantOrder candidate : orderRepo.findByRiderIdAndStatusAndPaymentSubmittedAtIsNull(
                riderId, MerchantOrderStatus.PENDING_PAYMENT)) {
            // Re-check under the row lock: the client may have submitted payment since the unlocked read.
            orderRepo.findByIdForUpdate(candidate.getId())
                .filter(o -> o.getStatus() == MerchantOrderStatus.PENDING_PAYMENT && o.getPaymentSubmittedAt() == null
                        && o.getRider() != null && riderId.equals(o.getRider().getId()))
                .ifPresent(o -> { returnToSearch(o); orderRepo.save(o); });
        }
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
        o.setStatusChangedAt(now);
    }
}
