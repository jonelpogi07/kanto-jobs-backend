package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "merchant_orders", indexes = {
        @Index(name = "idx_merchant_orders_merchant", columnList = "merchant_id, created_at DESC"),
        @Index(name = "idx_merchant_orders_client", columnList = "client_id, created_at DESC"),
        @Index(name = "idx_merchant_orders_status", columnList = "status"),
        @Index(name = "idx_merchant_orders_reference", columnList = "reference_number"),
        @Index(name = "idx_merchant_orders_gig", columnList = "gig_id")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MerchantOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "merchant_id", nullable = false)
    private Merchant merchant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    @ElementCollection
    @CollectionTable(name = "merchant_order_items", joinColumns = @JoinColumn(name = "order_id"))
    @Builder.Default
    private List<OrderItem> items = new ArrayList<>();

    private Double itemSubtotal;
    private Integer feePercent;
    private Integer feeGigCoins;

    private String barangay;
    private String city;
    private String landmark;
    private Double dropoffLat;
    private Double dropoffLng;
    private String dropoffLabel;
    @Enumerated(EnumType.STRING)
    private JobTiming timing;
    private LocalDateTime scheduledAt;
    private String estimatedDuration;
    private Double riderFee;
    private Boolean isNegotiable;
    @ElementCollection
    @CollectionTable(name = "merchant_order_payment_methods", joinColumns = @JoinColumn(name = "order_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method")
    @Builder.Default
    private List<PaymentMethod> riderFeePaymentMethods = new ArrayList<>();

    @Column(name = "reference_number", nullable = false, length = 100)
    private String referenceNumber;
    @Column(length = 1000)
    private String proofUrl;
    @Column(length = 30)
    private String clientGcashNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private MerchantOrderStatus status = MerchantOrderStatus.PENDING_PAYMENT;

    private Long paymentReviewedBy;
    private LocalDateTime paymentReviewedAt;
    @Column(length = 1000)
    private String adminNote;
    @Column(length = 500)
    private String declineReason;

    private LocalDateTime merchantDeadline;
    private LocalDateTime riderDeadline;
    private LocalDateTime outForDeliveryAt;

    @Column(name = "gig_id")
    private Long gigId;
    @Builder.Default
    private Boolean preparedBeforeRiderQuit = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private OrderRefundStatus refundStatus = OrderRefundStatus.NONE;
    @Column(length = 100)
    private String refundReference;
    private LocalDateTime refundedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private OrderPayoutStatus payoutStatus = OrderPayoutStatus.NOT_DUE;
    @Column(length = 100)
    private String payoutReference;
    private LocalDateTime paidOutAt;
    private Long paidOutBy;

    @Builder.Default
    private LocalDateTime createdAt = ManilaTime.now();
    @Builder.Default
    private LocalDateTime updatedAt = ManilaTime.now();

    @PreUpdate
    void touch() { updatedAt = ManilaTime.now(); }
}
