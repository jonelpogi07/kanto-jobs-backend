package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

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
    private Long reportId;
    private LocalDateTime reportedAt;
    private LocalDateTime appealDeadline;
    private Boolean gigCoinRefunded;
    private LocalDateTime refundedAt;
}