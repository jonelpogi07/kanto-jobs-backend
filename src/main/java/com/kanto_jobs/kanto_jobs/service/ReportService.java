package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.CreateChatReportRequest;
import com.kanto_jobs.kanto_jobs.dto.CreateReportRequest;
import com.kanto_jobs.kanto_jobs.dto.ReportDTO;
import com.kanto_jobs.kanto_jobs.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;

@Service
@RequiredArgsConstructor
public class ReportService {
    private static final Set<String> CHAT_REPORT_REASONS = Set.of(
        "Data farming / Asking for personal info",
        "Off-platform contact or payment request",
        "Scam / Fake gig",
        "Harassment / Abusive behavior",
        "Other"
    );

    private final ReportRepository reportRepo;
    private final JobPostRepository jobRepo;
    private final ApplicationRepository applicationRepo;
    private final ChatMessageRepository chatMessageRepo;
    private final ChatNotificationService chatNotificationService;

    @Transactional
    public ReportDTO createReport(User reporter, CreateReportRequest req) {
        JobPost job = jobRepo.findById(req.getJobId()).orElseThrow();
        Application application = null;
        User targetUser = null;

        boolean isPoster = job.getPoster() != null && job.getPoster().getId().equals(reporter.getId());
        if (req.getApplicationId() != null) {
            application = applicationRepo.findById(req.getApplicationId()).orElseThrow();
            targetUser = application.getApplicant().getId().equals(reporter.getId()) ? job.getPoster() : application.getApplicant();
        } else {
            targetUser = job.getPoster();
        }

        if (!isPoster && (application == null || !application.getApplicant().getId().equals(reporter.getId()))) {
            throw new ResponseStatusException(FORBIDDEN, "Only the poster or an applicant of this gig can report it");
        }
        if (job.getReportId() != null) {
            throw new ResponseStatusException(CONFLICT, "A report already exists for this gig");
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

    @Transactional
    public ReportDTO createChatReport(User reporter, Long threadId, CreateChatReportRequest req) {
        if (threadId == null || threadId <= 0) {
            throw new ResponseStatusException(BAD_REQUEST, "Only gig conversation threads can be reported here");
        }
        if (!CHAT_REPORT_REASONS.contains(req.getReason())) {
            throw new ResponseStatusException(BAD_REQUEST, "Choose a valid report reason");
        }

        Application application = applicationRepo.findByIdForUpdate(threadId).orElseThrow();
        JobPost job = application.getJob();
        User applicant = application.getApplicant();
        Long reporterId = reporter.getId();
        Long applicantId = applicant.getId();
        Long posterId = job.getPoster().getId();
        if (!reporterId.equals(applicantId) && !reporterId.equals(posterId)) {
            throw new ResponseStatusException(FORBIDDEN, "Only participants in this chat can report it");
        }

        User target = reporterId.equals(applicantId) ? job.getPoster() : applicant;
        if (reporterId.equals(target.getId())) {
            throw new ResponseStatusException(BAD_REQUEST, "You cannot report yourself");
        }
        if (reportRepo.existsByTypeAndReporterIdAndChatThreadIdAndTargetUserIdAndStatusIn(
                ReportType.CHAT_REPORT,
                reporterId,
                threadId,
                target.getId(),
                List.of(ReportStatus.PENDING, ReportStatus.APPEALED))) {
            throw new ResponseStatusException(CONFLICT, "You already have an active report for this conversation");
        }

        List<ChatMessage> recentMessages =
            new ArrayList<>(chatMessageRepo.findTop10ByThreadIdOrderByCreatedAtDescIdDesc(threadId));
        Collections.reverse(recentMessages);
        String note = req.getNote() == null || req.getNote().isBlank()
            ? null
            : ChatSnapshotBuilder.cleanText(req.getNote().trim());
        Report report = Report.builder()
            .reporter(reporter)
            .targetUser(target)
            .job(job)
            .application(application)
            .type(ReportType.CHAT_REPORT)
            .chatThreadId(threadId)
            .chatSnapshot(ChatSnapshotBuilder.build(recentMessages))
            .reason(req.getReason())
            .note(note)
            .status(ReportStatus.PENDING)
            .reportedAt(ManilaTime.now())
            .build();
        return toDto(reportRepo.save(report));
    }
}