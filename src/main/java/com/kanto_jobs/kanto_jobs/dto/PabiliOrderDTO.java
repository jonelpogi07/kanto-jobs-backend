package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus;
import com.kanto_jobs.kanto_jobs.domain.RiderPaymentMethod;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class PabiliOrderDTO {
    private Long id;
    private Long clientId;
    private String clientName;
    private List<String> items;
    private Double estimatedBudget;
    private Double pickupLat;
    private Double pickupLng;
    private String pickupLabel;
    private Double dropoffLat;
    private Double dropoffLng;
    private String dropoffLabel;
    private String barangay;
    private String city;
    private String landmark;
    private String notes;
    private RiderPaymentMethod paymentMethod;
    private Double distanceKm;
    private Boolean distanceEstimated;
    private Integer deliveryFee;
    /** Budget + delivery fee: what the client pays the rider up front. */
    private Double totalPayable;
    private MerchantOrderDTO.RiderView rider;
    private String referenceNumber;
    private String proofUrl;
    private String receiptUrl;
    private Double actualItemTotal;
    private Double changeDue;
    private Double extraDue;
    private PabiliOrderStatus status;
    private LocalDateTime searchStartedAt;
    private LocalDateTime riderAcceptedAt;
    private LocalDateTime paymentDeadline;
    private LocalDateTime paymentSubmittedAt;
    private LocalDateTime paymentConfirmedAt;
    private LocalDateTime statusChangedAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime flaggedAt;
    private String flagReason;
    private Integer notReceivedCount;
    /** The client has paid (or it is COD), so they can report a rider who goes quiet. */
    private Boolean canReportRider;
    /** Chat thread between the client and the rider; null until a rider is attached. */
    private Long chatThreadId;
    /** Only for the order's client and the merchant owner while a rider is attached and the order is active. */
    private RiderLocationDTO riderLocation;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
