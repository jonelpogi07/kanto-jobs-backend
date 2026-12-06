package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "applications", indexes = {
        @Index(name = "idx_app_job", columnList = "job_id"),
        @Index(name = "idx_app_applicant", columnList = "applicant_id"),
        @Index(name = "idx_app_status", columnList = "status")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Application {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne
    private JobPost job;
    @ManyToOne
    private User applicant;
    @Column(length = 2000)
    private String pitch;
    /** The gigster's own price, offered with the pitch. Null means "at the posted budget". */
    private Double quoteAmount;
    /** The gig budget replaced by the quoted price when a quotation offer was made. Null if none. */
    private Double agreedFromAmount;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private ApplicationStatus status = ApplicationStatus.PENDING;
    @Builder.Default
    private LocalDateTime createdAt = ManilaTime.now();
    private Long reportId;
    @Builder.Default
    private Boolean reportedByMe = false;
}