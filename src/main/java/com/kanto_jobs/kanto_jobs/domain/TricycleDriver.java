package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

// Partial unique indexes (uk_driver_toda_body, uk_driver_plate) exist only in V23; JPA cannot express WHERE clauses.
@Entity
@Table(name = "tricycle_drivers", indexes = {
        @Index(name = "idx_driver_toda_status", columnList = "toda_id,status")
}, uniqueConstraints = @UniqueConstraint(name = "uk_driver_user", columnNames = "user_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TricycleDriver {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "toda_id", nullable = false)
    private Toda toda;
    @Column(nullable = false, length = 40)
    private String licenseNumber;
    @Column(nullable = false, length = 1000)
    private String licenseUrl;
    @Column(nullable = false, length = 12)
    private String plateNumber;
    @Column(nullable = false, length = 12)
    private String bodyNumber;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private TricycleDriverStatus status = TricycleDriverStatus.PENDING_TODA;
    @Enumerated(EnumType.STRING)
    @Column(length = 8)
    private RejectedBy rejectedBy;
    @Column(length = 500)
    private String rejectionReason;
    private LocalDateTime todaReviewedAt;
    private LocalDateTime adminReviewedAt;
    private String adminReviewedBy;
    @Builder.Default
    private LocalDateTime createdAt = ManilaTime.now();
    @Builder.Default
    private LocalDateTime updatedAt = ManilaTime.now();
}
