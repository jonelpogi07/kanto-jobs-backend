package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "job_posts", indexes = {
        @Index(name = "idx_job_status", columnList = "status"),
        @Index(name = "idx_job_poster", columnList = "poster_id"),
        @Index(name = "idx_job_barangay_city", columnList = "barangay,city")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JobPost {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    @Column(length = 2000)
    private String description;
    @Enumerated(EnumType.STRING)
    private JobCategory category;
    @Enumerated(EnumType.STRING)
    private CompensationType compensationType;
    private Double amount;
    @ElementCollection
    @Enumerated(EnumType.STRING)
    private List<PaymentMethod> paymentMethods;
    private String barangay;
    private String city;
    private String landmark;
    /** Map pin of the gig. Null on old gigs that only have barangay text. */
    private Double locationLat;
    private Double locationLng;
    @Enumerated(EnumType.STRING)
    private JobTiming timing;
    private LocalDateTime scheduledAt;
    private String estimatedDuration;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private JobStatus status = JobStatus.OPEN;
    @ManyToOne
    private User poster;
    @Builder.Default
    private Integer applicantCount = 0;
    private Long acceptedApplicationId;
    @ElementCollection
    @jakarta.persistence.Column(columnDefinition = "TEXT")
    private List<String> images;
    @Builder.Default
    private LocalDateTime createdAt = ManilaTime.now();
    @Builder.Default
    private LocalDateTime updatedAt = ManilaTime.now();
    private Boolean isNegotiable;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private GigSourceType sourceType = GigSourceType.STANDARD;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private GigVisibility visibility = GigVisibility.PUBLIC;
    private Long targetProviderId;
    @Column(name = "merchant_order_id")
    private Long merchantOrderId;
    /** Set on a direct booking made from a gigster's service list. */
    private Long targetGigsterId;
    @ElementCollection
    @CollectionTable(name = "job_order_items", joinColumns = @JoinColumn(name = "job_id"))
    @Builder.Default
    private List<OrderItem> orderItems = new java.util.ArrayList<>();
    @Builder.Default
    private Double itemSubtotal = 0.0;
    @Builder.Default
    private Double serviceFee = 0.0;
    private Long reportId;
    private LocalDateTime reportedAt;
    private LocalDateTime appealDeadline;
    private Boolean gigCoinRefunded;
    private LocalDateTime refundedAt;
    @Builder.Default
    private Boolean gigCoinCompletionProcessed = false;
    /** GigCoins actually charged to post this gig, used to refund the exact amount on cancellation. */
    private Integer gigPostCost;
    @Column(name = "is_screened", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private Boolean isScreened = false;
    @Column(name = "screening_unlocked_at")
    private LocalDateTime screeningUnlockedAt;
    @Column(name = "screening_fee_paid")
    private Integer screeningFeePaid;

    @Enumerated(EnumType.STRING)
    @Column(name = "tricycle_mode", length = 16)
    private TricycleMode tricycleMode;
    private Double pickupLat;
    private Double pickupLng;
    private String pickupLabel;
    private Double dropoffLat;
    private Double dropoffLng;
    private String dropoffLabel;
    @Column(length = 100)
    private String pickupBarangay;
    @Column(length = 100)
    private String pickupCity;
    @Column(length = 100)
    private String dropoffBarangay;
    @Column(length = 100)
    private String dropoffCity;
    @Enumerated(EnumType.STRING)
    @Column(name = "dispatch_stage", length = 16)
    private DispatchStage dispatchStage;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dispatch_toda_id")
    private Toda dispatchToda;
    private LocalDateTime dispatchExpiresAt;
    @ElementCollection
    @CollectionTable(name = "job_dispatch_attempts", joinColumns = @JoinColumn(name = "job_id"))
    @Column(name = "toda_id")
    @Builder.Default
    private Set<Long> attemptedTodaIds = new LinkedHashSet<>();

    @PostLoad
    @PrePersist
    @PreUpdate
    private void applyCatalogDefaults() {
        if (sourceType == null) sourceType = GigSourceType.STANDARD;
        if (visibility == null) visibility = GigVisibility.PUBLIC;
        if (orderItems == null) orderItems = new java.util.ArrayList<>();
        if (itemSubtotal == null) itemSubtotal = 0.0;
        if (serviceFee == null) serviceFee = 0.0;
        if (gigCoinCompletionProcessed == null) gigCoinCompletionProcessed = false;
        if (isScreened == null) isScreened = false;
        if (attemptedTodaIds == null) attemptedTodaIds = new LinkedHashSet<>();
    }
}