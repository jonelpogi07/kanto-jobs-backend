package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "pabili_orders", indexes = {
        @Index(name = "idx_pabili_orders_client", columnList = "client_id, created_at DESC"),
        @Index(name = "idx_pabili_orders_rider", columnList = "rider_id"),
        @Index(name = "idx_pabili_orders_status", columnList = "status")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PabiliOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    /** Null until a rider accepts; set atomically by PabiliOrderRepository.claim. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rider_id")
    private PartnerRider rider;

    @ElementCollection
    @CollectionTable(name = "pabili_order_items", joinColumns = @JoinColumn(name = "order_id"))
    @Column(name = "item", length = 300)
    @Builder.Default
    private List<String> items = new ArrayList<>();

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
    @Column(length = 500)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private RiderPaymentMethod paymentMethod;
    private Double distanceKm;
    private Boolean distanceEstimated;
    private Integer deliveryFee;

    @Column(length = 100)
    private String referenceNumber;
    @Column(length = 1000)
    private String proofUrl;
    @Column(length = 1000)
    private String receiptUrl;
    private Double actualItemTotal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private PabiliOrderStatus status = PabiliOrderStatus.SEARCHING_RIDER;

    private LocalDateTime searchStartedAt;
    /** Set by the dispatch sweep once the 2-5 km ring was pushed; cleared whenever the order re-enters SEARCHING_RIDER. */
    private LocalDateTime ringWidenedAt;
    private LocalDateTime riderAcceptedAt;
    private LocalDateTime paymentDeadline;
    private LocalDateTime paymentSubmittedAt;
    private LocalDateTime paymentConfirmedAt;
    private LocalDateTime statusChangedAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime flaggedAt;
    @Column(length = 300)
    private String flagReason;
    @Builder.Default
    private Integer notReceivedCount = 0;

    @Builder.Default
    private LocalDateTime createdAt = ManilaTime.now();
    @Builder.Default
    private LocalDateTime updatedAt = ManilaTime.now();

    @PreUpdate
    void touch() { updatedAt = ManilaTime.now(); }
}
