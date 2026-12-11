package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.JobPostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

/** Builds the Padeliver delivery gig for a paid, accepted order. */
@Service
@RequiredArgsConstructor
public class MerchantOrderGigFactory {
    private final TricycleDispatchService dispatchService;
    private final JobPostRepository jobRepo;

    public JobPost createAndDispatch(MerchantOrder order) {
        Merchant merchant = order.getMerchant();
        String title = "Order from " + merchant.getName();
        JobPost job = JobPost.builder()
            .title(title.length() <= 200 ? title : title.substring(0, 200))
            .description("Pick up and deliver the selected items from " + merchant.getName() + ".")
            .category(JobCategory.ERRANDS_DELIVERY)
            .compensationType(CompensationType.FIXED)
            .amount(order.getRiderFee())
            .paymentMethods(new ArrayList<>(order.getRiderFeePaymentMethods()))
            .barangay(order.getBarangay())
            .city(order.getCity())
            .landmark(order.getLandmark())
            .timing(order.getTiming())
            .scheduledAt(order.getScheduledAt())
            .estimatedDuration(order.getEstimatedDuration())
            .isNegotiable(Boolean.TRUE.equals(order.getIsNegotiable()))
            .poster(order.getClient())
            .status(JobStatus.OPEN)
            .sourceType(GigSourceType.MERCHANT)
            .visibility(GigVisibility.PUBLIC)
            .targetProviderId(merchant.getId())
            .merchantOrderId(order.getId())
            .gigPostCost(0)
            .isScreened(false)
            .orderItems(new ArrayList<>(order.getItems()))
            .itemSubtotal(order.getItemSubtotal())
            .serviceFee(order.getRiderFee())
            .tricycleMode(TricycleMode.PADELIVER)
            .pickupLat(merchant.getLat()).pickupLng(merchant.getLng()).pickupLabel(merchant.getName())
            .dropoffLat(order.getDropoffLat()).dropoffLng(order.getDropoffLng())
            .dropoffLabel(order.getDropoffLabel())
            .build();
        dispatchService.start(job);
        return jobRepo.save(job);
    }
}
