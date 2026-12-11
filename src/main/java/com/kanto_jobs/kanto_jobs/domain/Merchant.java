package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "merchants", indexes = {
        @Index(name = "idx_merchant_owner", columnList = "owner_id"),
        @Index(name = "idx_merchant_barangay_city", columnList = "barangay,city"),
        @Index(name = "idx_merchant_open", columnList = "is_open"),
        @Index(name = "idx_merchant_review_status", columnList = "is_verified,is_active")
}, uniqueConstraints = @UniqueConstraint(name = "uk_merchant_owner", columnNames = "owner_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Merchant {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User owner;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(length = 500)
    private String tagline;
    @Column(length = 1000)
    private String bannerImage;
    @ElementCollection
    @CollectionTable(
            name = "merchant_categories",
            joinColumns = @JoinColumn(name = "merchant_id"),
            uniqueConstraints = @UniqueConstraint(columnNames = {"merchant_id", "category"}))
    @Column(name = "category", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Set<MerchantCategory> categories = new LinkedHashSet<>();
    @Column(nullable = false, length = 120)
    private String barangay;
    @Column(nullable = false, length = 120)
    private String city;
    private Double lat;
    private Double lng;
    @Column(name = "is_open", nullable = false)
    @Builder.Default
    private Boolean isOpen = true;
    @Column(name = "is_verified", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private Boolean isVerified = false;
    @Column(name = "is_active", nullable = false, columnDefinition = "boolean default true")
    @Builder.Default
    private Boolean isActive = true;
    @Builder.Default
    private Double ratingAverage = 0.0;
    @Builder.Default
    private Integer ratingCount = 0;
    @Builder.Default
    private Integer prepTimeMin = 15;
    @Builder.Default
    private Integer prepTimeMax = 20;
    @Column(name = "completion_gig_coins_deduction", nullable = false, columnDefinition = "integer default 0")
    @Builder.Default
    private Integer completionGigCoinsDeduction = 0;
    @Column(name = "gcash_account_name", length = 200)
    private String gcashAccountName;
    @Column(name = "gcash_mobile_number", length = 30)
    private String gcashMobileNumber;
    @Column(name = "gcash_qr_url", columnDefinition = "TEXT")
    private String gcashQrUrl;
    @Column(name = "completion_fee_percent", nullable = false, columnDefinition = "integer default 10")
    @Builder.Default
    private Integer completionFeePercent = 10;
    @Column(name = "gig_post_cost", columnDefinition = "integer")
    private Integer gigPostCost;
    @Column(name = "screening_unlock_cost")
    private Integer screeningUnlockCost;
    @Builder.Default
    private LocalDateTime createdAt = ManilaTime.now();
    @Builder.Default
    private LocalDateTime updatedAt = ManilaTime.now();
    @OneToMany(mappedBy = "merchant", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<MerchantProduct> products = new ArrayList<>();

    @PrePersist
    private void applyGigCoinDefaults() {
        if (completionGigCoinsDeduction == null) completionGigCoinsDeduction = 0;
    }
}
