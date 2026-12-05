package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class GigCoinRefundService {
    private final ReportRepository reportRepo;
    private final AppealRepository appealRepo;
    private final UserRepository userRepo;
    private final JobPostRepository jobRepo;
    private final ApplicationRepository applicationRepo;
    private final ChatMessageRepository chatMessageRepo;
    private final GigCoinLedgerService gigCoinLedgerService;

    @Scheduled(fixedRate = 3600000) // Run every hour
    @Transactional
    public void evaluateGigCoinRefunds() {
        log.info("Evaluating GigCoin refunds for expired appeals...");
        LocalDateTime now = ManilaTime.now();
        
        // Find reports where appeal deadline has passed and no appeal was filed, or appeal was rejected
        List<Report> pendingReports = reportRepo.findAll().stream()
            .filter(r -> r.getStatus() == ReportStatus.PENDING && r.getAppealDeadline() != null && r.getAppealDeadline().isBefore(now))
            .toList();
        
        for (Report report : pendingReports) {
            processRefund(report);
        }
        
        // Also check appealed reports where appeal was rejected
        List<Report> appealedReports = reportRepo.findAll().stream()
            .filter(r -> r.getStatus() == ReportStatus.APPEALED && r.getAppealDeadline() != null && r.getAppealDeadline().isBefore(now))
            .toList();
        
        for (Report report : appealedReports) {
            // Check if appeal was rejected
            Appeal appeal = appealRepo.findByReportId(report.getId()).orElse(null);
            if (appeal != null && appeal.getStatus() == AppealStatus.REJECTED) {
                processRefund(report);
            }
        }
    }
    
    private void processRefund(Report candidate) {
        Report report = reportRepo.findByIdForUpdate(candidate.getId()).orElse(null);
        if (report == null) return;
        if (Boolean.TRUE.equals(report.getRefunded())) {
            return; // Already refunded
        }
        
        // Determine who gets the refund based on who reported
        // If client reported gigster no-show, refund goes to client
        // If gigster reported client no-show, refund goes to gigster
        User reporter = report.getReporter();
        int refundAmount = resolveRefundAmount(report, reporter);
        if (reporter != null && refundAmount > 0) {
            User lockedReporter = userRepo.findByIdForUpdate(reporter.getId()).orElseThrow();
            gigCoinLedgerService.creditUser(lockedReporter, refundAmount, TransactionType.REPORT_REFUND,
                "No-show report refund #" + report.getId(), report.getJob(), "system");
            reporter = lockedReporter;
            log.info("Refunded {} GigCoin(s) to user {} for report {}", refundAmount, reporter.getId(), report.getId());
        }
        
        report.setRefunded(true);
        report.setRefundedAt(ManilaTime.now());
        report.setStatus(ReportStatus.REFUNDED);
        reportRepo.save(report);
        
        // Update job/application gigCoinRefunded flag
        if (report.getJob() != null) {
            JobPost job = report.getJob();
            job.setGigCoinRefunded(true);
            job.setRefundedAt(ManilaTime.now());
            jobRepo.save(job);
        }
        
        if (report.getApplication() != null) {
            Application app = report.getApplication();
            // Application doesn't have gigCoinRefunded field, but job does
        }
        
        // Create system message in chat thread
        if (report.getApplication() != null) {
            Long threadId = -report.getId(); // Report thread uses negative ID
            ChatMessage systemMsg = ChatMessage.builder()
                .threadId(threadId)
                .sender(null) // System message
                .body("GigCoin refunded: " + refundAmount + " GigCoin" + (refundAmount == 1 ? "" : "s")
                    + " has been refunded to " + reporter.getFirstName() + " " + reporter.getLastName())
                .type("system")
                .build();
            chatMessageRepo.save(systemMsg);
        }
    }

    private int resolveRefundAmount(Report report, User reporter) {
        JobPost job = report.getJob();
        if (job != null && reporter != null && job.getPoster() != null
                && reporter.getId().equals(job.getPoster().getId())
                && job.getSourceType() != GigSourceType.SERVICE
                && job.getScreeningFeePaid() != null) {
            return Math.max(0, job.getScreeningFeePaid());
        }
        return 1;
    }
}