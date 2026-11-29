package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.CreateReportRequest;
import com.kanto_jobs.kanto_jobs.dto.ReportDTO;
import com.kanto_jobs.kanto_jobs.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
public class ReportService {
    private final ReportRepository reportRepo;
    private final JobPostRepository jobRepo;
    private final ApplicationRepository applicationRepo;
    private final ChatNotificationService chatNotificationService;

    @Transactional
    public ReportDTO createReport(User reporter, CreateReportRequest req) {
        JobPost job = jobRepo.findById(req.getJobId()).orElseThrow();
        Application application = null;
        User targetUser = null;

        if (req.getApplicationId() != null) {
            application = applicationRepo.findById(req.getApplicationId()).orElseThrow();
            targetUser = application.getApplicant().getId().equals(reporter.getId()) ? job.getPoster() : application.getApplicant();
        } else {
            targetUser = job.getPoster();
        }

        Report r = Report.builder()
            .reporter(reporter)
            .targetUser(targetUser)
            .job(job)
            .application(application)
            .reason(req.getReason())
            .note(req.getNote())
            .status(ReportStatus.PENDING)
            .reportedAt(ManilaTime.now())
            .appealDeadline(ManilaTime.now().plusHours(24))
            .build();
        reportRepo.save(r);

        // Update job/application with report info
        job.setReportId(r.getId());
        job.setReportedAt(ManilaTime.now());
        job.setAppealDeadline(ManilaTime.now().plusHours(24));
        jobRepo.save(job);

        if (application != null) {
            application.setReportId(r.getId());
            applicationRepo.save(application);
        }

        boolean reporterIsClient = reporter.getId().equals(job.getPoster().getId());
        chatNotificationService.postReportNotice(r, reporterIsClient ? "Client" : "Gigster");

        return toDto(r);
    }

    public ReportDTO toDto(Report r) {
        ReportDTO d = new ReportDTO();
        d.setId(r.getId());
        d.setReporterId(r.getReporter().getId());
        d.setTargetUserId(r.getTargetUser().getId());
        d.setJobId(r.getJob().getId());
        d.setApplicationId(r.getApplication() != null ? r.getApplication().getId() : null);
        d.setReason(r.getReason());
        d.setNote(r.getNote());
        d.setStatus(r.getStatus());
        d.setReportedAt(r.getReportedAt());
        d.setAppealDeadline(r.getAppealDeadline());
        d.setAppealReason(r.getNote());
        d.setAppealedAt(r.getAppealedAt());
        d.setRefunded(r.getRefunded());
        d.setRefundedAt(r.getRefundedAt());
        return d;
    }
}