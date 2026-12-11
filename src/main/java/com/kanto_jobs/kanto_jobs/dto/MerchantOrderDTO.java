package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.*;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class MerchantOrderDTO {
    private Long id;
    private Long merchantId;
    private String merchantName;
    private Integer merchantPrepTimeMin;
    private Integer merchantPrepTimeMax;
    private Long clientId;
    private String clientName;
    private List<OrderItem> items;
    private Double itemSubtotal;
    private Integer feePercent;
    private Integer feeGigCoins;
    private Double riderFee;
    private String dropoffLabel;
    private String barangay;
    private String city;
    private String landmark;
    private String referenceNumber;
    private String proofUrl;
    private String clientGcashNumber;
    private MerchantOrderStatus status;
    private String declineReason;
    private String adminNote;
    private LocalDateTime merchantDeadline;
    private LocalDateTime riderDeadline;
    private Long gigId;
    private Boolean preparedBeforeRiderQuit;
    private OrderRefundStatus refundStatus;
    private String refundReference;
    private LocalDateTime refundedAt;
    private OrderPayoutStatus payoutStatus;
    private String payoutReference;
    private LocalDateTime paidOutAt;
    /** Only filled for an admin or the merchant owner. */
    private String merchantGcashAccountName;
    private String merchantGcashMobileNumber;
    private String merchantGcashQrUrl;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
