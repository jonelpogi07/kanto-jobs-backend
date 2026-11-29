package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.AppealStatus;
import com.kanto_jobs.kanto_jobs.domain.ReportStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AdminReportDTO {
    private Long id;
    private Long reporterId;
    private String reporterName;
    private Long targetUserId;
    private String targetName;
    private Long jobId;
    private String jobTitle;
    private Long applicationId;
    private String reason;
    private String note;
    private ReportStatus status;
    private LocalDateTime reportedAt;
    private LocalDateTime appealDeadline;
    private LocalDateTime appealedAt;
    private String appealReason;
    private AppealStatus appealStatus;
    private Boolean refunded;
    private LocalDateTime refundedAt;
}