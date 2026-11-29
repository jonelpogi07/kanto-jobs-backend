package com.kanto_jobs.kanto_jobs.domain;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "reports", indexes = {
        @Index(name = "idx_report_reporter", columnList = "reporter_id"),
        @Index(name = "idx_report_target", columnList = "target_user_id"),
        @Index(name = "idx_report_job", columnList = "job_id"),
        @Index(name = "idx_report_app", columnList = "application_id"),
        @Index(name = "idx_report_status", columnList = "status")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Report {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne
    private User reporter;
    @ManyToOne
    private User targetUser;
    @ManyToOne
    private JobPost job;
    @ManyToOne
    private Application application;
    private String reason;
    private String note;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private ReportStatus status = ReportStatus.PENDING;
    @Builder.Default
    private LocalDateTime reportedAt = ManilaTime.now();
    private LocalDateTime appealDeadline;
    private LocalDateTime appealedAt;
    @Builder.Default
    private Boolean refunded = false;
    private LocalDateTime refundedAt;
}