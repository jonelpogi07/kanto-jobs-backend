package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.mapper.ApplicationMapper;
import com.kanto_jobs.kanto_jobs.repository.*;
import com.kanto_jobs.kanto_jobs.service.ApplicationAccessService;
import com.kanto_jobs.kanto_jobs.service.ChatNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/applications")
@RequiredArgsConstructor
public class ApplicationController {
    private final ApplicationRepository appRepo;
    private final JobPostRepository jobRepo;
    private final UserRepository userRepo;
    private final ReportRepository reportRepo;
    private final ReviewRepository reviewRepo;
    private final ApplicationAccessService accessService;
    private final ChatNotificationService chatNotificationService;
    private final GigsterServiceRepository gigsterServiceRepository;

    @GetMapping("/mine")
    public Page<ApplicationDTO> mine(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long uid = accessService.currentUser().getId();
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 50), Sort.by(Sort.Order.desc("createdAt")));
        return appRepo.findByApplicantId(uid, pageable).map(this::toDto);
    }

    @GetMapping("/job/{jobId}")
    public Page<ApplicationDTO> byJob(@PathVariable Long jobId,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        JobPost job = accessService.getJobForPoster(jobId);
        requireScreeningUnlocked(job);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 50), Sort.by(Sort.Order.desc("createdAt")));
        return appRepo.findByJobId(jobId, pageable).map(this::toDto);
    }

    private ApplicationDTO toDto(Application a) {
        ApplicationDTO dto = ApplicationMapper.toDto(a);
        dto.getApplicant().setSkills(com.kanto_jobs.kanto_jobs.mapper.GigsterServiceMapper.skillNames(
            gigsterServiceRepository.findByOwnerIdOrderBySortOrderAscIdAsc(a.getApplicant().getId())));
        return dto;
    }

    @Transactional
    @PostMapping("/{id}/screen")
    public ApplicationDTO screen(@PathVariable Long id) {
        Application a = accessService.getApplicationForPoster(id);
        requireScreeningUnlocked(a.getJob());
        if (a.getStatus() != ApplicationStatus.PENDING
                && a.getStatus() != ApplicationStatus.INVITED
                && a.getStatus() != ApplicationStatus.SCREENING) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "This application can no longer be screened");
        }
        a.setStatus(ApplicationStatus.SCREENING); appRepo.save(a);
        return toDto(a);
    }

@Transactional
    @PostMapping("/{id}/accept")
    public ApplicationDTO accept(@PathVariable Long id) {
        Application a = accessService.getApplicationForPoster(id);
        JobPost j = jobRepo.findByIdForUpdate(a.getJob().getId()).orElseThrow();
        requireScreeningUnlocked(j);
        if (j.getAcceptedApplicationId() != null && !j.getAcceptedApplicationId().equals(a.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "This gig already has an accepted gigster");
        }
        if (j.getStatus() != JobStatus.OPEN) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "This gig can no longer be accepted");
        }
        if (a.getStatus() != ApplicationStatus.SCREENING && a.getStatus() != ApplicationStatus.PENDING) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "This application can no longer be accepted");
        }
        // Two-way accept: the poster's accept is an offer. The gigster confirms in
        // /respond-invitation, which sets ACCEPTED and moves the gig to IN_PROGRESS.
        a.setStatus(ApplicationStatus.OFFERED);
        appRepo.save(a);
        chatNotificationService.postOfferNotice(a);
        return toDto(a);
    }

    /**
     * Client agrees to the gigster's quotation and sends the offer. The quoted price only becomes
     * the gig budget when the gigster accepts (see respondInvitation), so a dead offer leaves the
     * posted budget untouched.
     */
    @Transactional
    @PostMapping("/{id}/accept-quotation")
    public ApplicationDTO acceptQuotation(@PathVariable Long id) {
        Application a = accessService.getApplicationForPoster(id);
        JobPost j = jobRepo.findByIdForUpdate(a.getJob().getId()).orElseThrow();
        requireScreeningUnlocked(j);
        if (a.getQuoteAmount() == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "This applicant did not send a quotation");
        }
        if (j.getStatus() != JobStatus.OPEN
                || (j.getAcceptedApplicationId() != null && !j.getAcceptedApplicationId().equals(a.getId()))) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "This gig is no longer available");
        }
        if (a.getStatus() != ApplicationStatus.PENDING && a.getStatus() != ApplicationStatus.SCREENING) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "This application can no longer be accepted");
        }
        // Remember the budget the quoted price replaces: it is applied on acceptance and
        // restored if this offer dies before the gigster accepts.
        a.setAgreedFromAmount(j.getAmount());
        a.setStatus(ApplicationStatus.OFFERED);
        appRepo.save(a);
        chatNotificationService.postOfferNotice(a);
        return toDto(a);
    }

    /** Reverts the gig budget to the pre-quotation amount when a quotation offer dies while the gig is still open. */
    private boolean restoreBudgetIfQuotationOfferDied(Application app, JobPost job) {
        if (app.getAgreedFromAmount() == null
                || job.getStatus() != JobStatus.OPEN
                || job.getAcceptedApplicationId() != null) {
            return false;
        }
        job.setAmount(app.getAgreedFromAmount());
        job.setUpdatedAt(ManilaTime.now());
        jobRepo.save(job);
        app.setAgreedFromAmount(null);
        return true;
    }

    @Transactional
    @PostMapping("/{id}/decline")
    public ApplicationDTO decline(@PathVariable Long id) {
        Application a = accessService.getApplicationForPoster(id);
        JobPost job = jobRepo.findByIdForUpdate(a.getJob().getId()).orElseThrow();
        requireScreeningUnlocked(job);
        a.setStatus(ApplicationStatus.REJECTED);
        restoreBudgetIfQuotationOfferDied(a, job);
        appRepo.save(a);
        decrementApplicantCount(job);
        return toDto(a);
    }

@Transactional
    @PostMapping("/{id}/cancel")
    public ApplicationDTO cancel(@PathVariable Long id) {
        Application a = accessService.getApplicationForApplicantForUpdate(id);
        boolean wasAccepted = a.getStatus() == ApplicationStatus.ACCEPTED;
        JobPost job = jobRepo.findByIdForUpdate(a.getJob().getId()).orElseThrow();
        a.setStatus(ApplicationStatus.CANCELLED);
        boolean budgetRestored = restoreBudgetIfQuotationOfferDied(a, job);
        appRepo.save(a);
        if (budgetRestored) chatNotificationService.postOfferEndedNotice(a, false);

        // Decrement applicant count on the job when applicant cancels
        decrementApplicantCount(job);

        if (wasAccepted) {
            // Mark the gig as cancelled (by the gigster). Do NOT reopen for other applicants.
            // The client can report the gigster; after the 24-hour appeal window with no appeal,
            // the GigCoin is refunded via GigCoinRefundService. Keep acceptedApplicationId so the
            // client's report targets this gigster.
            job.setStatus(JobStatus.CANCELLED);
            job.setUpdatedAt(ManilaTime.now());
            jobRepo.save(job);
            // Notify the client via a system message in the application's chat thread.
            chatNotificationService.postWithdrawalNotice(a.getId(), accessService.currentUser(), job.getTitle());
        }
        return toDto(a);
    }

    @Transactional
    @PostMapping("/{id}/invite")
    public ApplicationDTO invite(@PathVariable Long id) {
        Application a = accessService.getApplicationForPoster(id);
        requireScreeningUnlocked(a.getJob());
        if (a.getStatus() != ApplicationStatus.PENDING) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Can only invite pending applications");
        }
        a.setStatus(ApplicationStatus.INVITED);
        appRepo.save(a);
        chatNotificationService.postInvitationNotice(
            a.getId(), accessService.currentUser(), a.getApplicant(), a.getJob().getTitle());
        return toDto(a);
    }

    @Transactional
    @PostMapping("/{id}/respond-invitation")
    public ApplicationDTO respondInvitation(@PathVariable Long id, @RequestBody java.util.Map<String, String> body) {
        Application a = accessService.getApplicationForApplicantForUpdate(id);
        // INVITED = invited to apply (accepting joins the applicant pool);
        // OFFERED = poster picked this gigster (accepting hires them).
        boolean isOffer = a.getStatus() == ApplicationStatus.OFFERED;
        if (a.getStatus() != ApplicationStatus.INVITED && !isOffer) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Only a pending invitation or offer can be answered");
        }
        String response = body != null ? body.get("response") : null;
        if ("accept".equalsIgnoreCase(response) && !isOffer) {
            a.setStatus(ApplicationStatus.PENDING);
            appRepo.save(a);
            chatNotificationService.postInvitationAcceptedNotice(a);
        } else if ("accept".equalsIgnoreCase(response)) {
            JobPost job = a.getJob();
            if (job.getStatus() != JobStatus.OPEN
                    || (job.getAcceptedApplicationId() != null
                        && !job.getAcceptedApplicationId().equals(a.getId()))) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "This gig is no longer available");
            }
            requireScreeningUnlocked(job);
            a.setStatus(ApplicationStatus.ACCEPTED);
            // The agreed quotation price becomes the budget only now that the gigster accepted.
            if (a.getAgreedFromAmount() != null && a.getQuoteAmount() != null) {
                job.setAmount(a.getQuoteAmount());
                a.setAgreedFromAmount(null);
            }
            appRepo.save(a);
            job.setAcceptedApplicationId(a.getId());
            job.setStatus(JobStatus.IN_PROGRESS);
            job.setUpdatedAt(ManilaTime.now());
            jobRepo.save(job);
            chatNotificationService.postInvitationAcceptedNotice(a);
        } else if ("decline".equalsIgnoreCase(response)) {
            boolean budgetRestored = restoreBudgetIfQuotationOfferDied(a, a.getJob());
            a.setStatus(ApplicationStatus.REJECTED);
            appRepo.save(a);
            decrementApplicantCount(a.getJob());
            if (budgetRestored) chatNotificationService.postOfferEndedNotice(a, true);
        } else {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "response must be 'accept' or 'decline'");
        }
        return toDto(a);
    }

@Transactional
    @PostMapping("/{id}/report-no-show")
    public ApplicationDTO reportNoShow(@PathVariable Long id) {
        Application a = accessService.getApplicationForApplicant(id);
        User u = accessService.currentUser();
        if (a.getReportId() != null) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "A report already exists for this gig");
        }
        // The client can cancel after accepting; the gigster still needs to be able to report that.
        JobStatus jobStatus = a.getJob().getStatus();
        boolean withdrawnAfterAccept = jobStatus == JobStatus.CANCELLED && a.getJob().getAcceptedApplicationId() != null;
        if (!withdrawnAfterAccept && jobStatus != JobStatus.IN_PROGRESS && jobStatus != JobStatus.COMPLETED) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "You can only report a no-show on a gig that is in progress or completed");
        }
        // Create report
        Report r = Report.builder()
            .reporter(u)
            .targetUser(a.getJob().getPoster())
            .job(a.getJob())
            .application(a)
            .reason("No-show reported by gigster")
            .status(ReportStatus.PENDING)
            .reportedAt(ManilaTime.now())
            .appealDeadline(ManilaTime.now().plusHours(24))
            .build();
        reportRepo.save(r);
        // Update application with report info
        a.setReportId(r.getId());
        a.setReportedByMe(true);
        appRepo.save(a);
        chatNotificationService.postReportNotice(r, "Gigster");
        return toDto(a);
    }

    private void requireScreeningUnlocked(JobPost job) {
        if (job.getSourceType() != GigSourceType.SERVICE && !Boolean.TRUE.equals(job.getIsScreened())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Unlock screening before reviewing applicants");
        }
    }

    private void decrementApplicantCount(JobPost job) {
        if (job.getApplicantCount() != null && job.getApplicantCount() > 0) {
            job.setApplicantCount(job.getApplicantCount() - 1);
            jobRepo.save(job);
        }
    }

}
