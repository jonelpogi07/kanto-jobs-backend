package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "todas", indexes = {
        @Index(name = "idx_toda_status", columnList = "status")
}, uniqueConstraints = @UniqueConstraint(name = "uk_toda_president", columnNames = "president_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Toda {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "president_id", nullable = false)
    private User president;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(nullable = false, length = 120)
    private String barangay;
    @Column(nullable = false, length = 120)
    private String city;
    @Column(nullable = false)
    private Double lat;
    @Column(nullable = false)
    private Double lng;
    @Column(name = "ltfrb_permit_number", nullable = false, length = 60)
    private String ltfrbPermitNumber;
    @Column(name = "ltfrb_permit_url", nullable = false, length = 1000)
    private String ltfrbPermitUrl;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private TodaStatus status = TodaStatus.PENDING;
    @Column(length = 500)
    private String rejectionReason;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    @Builder.Default
    private LocalDateTime createdAt = ManilaTime.now();
    @Builder.Default
    private LocalDateTime updatedAt = ManilaTime.now();
}
