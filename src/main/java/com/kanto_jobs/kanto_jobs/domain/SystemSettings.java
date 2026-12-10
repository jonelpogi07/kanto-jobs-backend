package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "system_settings")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SystemSettings {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    @Builder.Default
    private Integer newAccountFreeGigCoins = 2;
    /** Server-side GCash exchange rate: GigCoins credited per 1 PHP of top-up. */
    @Column(nullable = false, columnDefinition = "integer default 1")
    @Builder.Default
    private Integer gcashGigCoinsPerPhp = 1;
    @Column(nullable = false)
    @Builder.Default
    private Integer standardGigPostCost = 1;
    @Column(nullable = false, columnDefinition = "integer default 25")
    @Builder.Default
    private Integer standardScreeningUnlockCost = 25;
    @Column(nullable = false, columnDefinition = "integer default 20")
    @Builder.Default
    private Integer minGigRate = 20;
    @Column(nullable = false)
    @Builder.Default
    private Boolean merchantsEnabled = true;
    @Column(nullable = false)
    @Builder.Default
    private Boolean servicesEnabled = true;
    @Column(nullable = false, columnDefinition = "boolean default true")
    @Builder.Default
    private Boolean propertiesEnabled = true;
    @Column(nullable = false, columnDefinition = "boolean default true")
    @Builder.Default
    private Boolean tricycleEnabled = true;
    @Column(nullable = false, columnDefinition = "integer default 10")
    @Builder.Default
    private Integer tricycleScreeningUnlockCost = 10;
    @Column(nullable = false, columnDefinition = "integer default 2")
    @Builder.Default
    private Integer tricycleDispatchMinutes = 2;
    @Column(nullable = false, columnDefinition = "double precision default 10")
    @Builder.Default
    private Double tricycleMaxRadiusKm = 10.0;

    @Column(length = 1000)
    private String gcashQrUrl;
    @Column(length = 1000)
    private String displayQrUrl;
    @Column(length = 200)
    private String gcashAccountName;
    @Column(length = 30)
    private String gcashMobileNumber;

    @Builder.Default
    private LocalDateTime createdAt = ManilaTime.now();
    @Builder.Default
    private LocalDateTime updatedAt = ManilaTime.now();
    private String updatedBy;

    @PrePersist
    void onCreate() {
        createdAt = updatedAt = ManilaTime.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = ManilaTime.now();
    }
}
