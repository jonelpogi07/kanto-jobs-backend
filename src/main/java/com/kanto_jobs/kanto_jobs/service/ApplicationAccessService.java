package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.Application;
import com.kanto_jobs.kanto_jobs.domain.ApplicationStatus;
import com.kanto_jobs.kanto_jobs.domain.JobPost;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.ApplicationRepository;
import com.kanto_jobs.kanto_jobs.repository.JobPostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@Service
@RequiredArgsConstructor
public class ApplicationAccessService {
    private final ApplicationRepository appRepo;
    private final JobPostRepository jobRepo;
    private final CurrentUser currentUser;

    public Application getApplicationForApplicant(Long applicationId) {
        User u = currentUser.requireNonAdmin();
        Application a = appRepo.findById(applicationId).orElseThrow();
        if (!a.getApplicant().getId().equals(u.getId())) {
            throw new ResponseStatusException(FORBIDDEN, "Only the applicant can access this application");
        }
        return a;
    }

    public Application getApplicationForApplicantForUpdate(Long applicationId) {
        User u = currentUser.requireNonAdmin();
        Application a = appRepo.findByIdForUpdate(applicationId).orElseThrow();
        if (!a.getApplicant().getId().equals(u.getId())) {
            throw new ResponseStatusException(FORBIDDEN, "Only the applicant can access this application");
        }
        return a;
    }

    public Application getApplicationForPoster(Long applicationId) {
        User u = currentUser.requireNonAdmin();
        Application a = appRepo.findById(applicationId).orElseThrow();
        if (!a.getJob().getPoster().getId().equals(u.getId())) {
            throw new ResponseStatusException(FORBIDDEN, "Only the poster can access this application");
        }
        return a;
    }

    public JobPost getJobForPoster(Long jobId) {
        JobPost job = jobRepo.findById(jobId).orElseThrow();
        User u = currentUser.requireNonAdmin();
        if (!job.getPoster().getId().equals(u.getId())) {
            throw new ResponseStatusException(FORBIDDEN, "Only the poster can access this job");
        }
        return job;
    }

    public boolean isApplicant(Application a) {
        User u = currentUser.getOrNull();
        return u != null && a.getApplicant().getId().equals(u.getId());
    }

    public boolean isPoster(Application a) {
        User u = currentUser.getOrNull();
        return u != null && a.getJob().getPoster().getId().equals(u.getId());
    }

    public boolean isParticipant(Application a) {
        return isApplicant(a) || isPoster(a);
    }

    public boolean canChat(Application a) {
        ApplicationStatus status = a.getStatus();
        // OFFERED stays open so the gigster can ask before confirming.
        return status == ApplicationStatus.SCREENING || status == ApplicationStatus.OFFERED
            || status == ApplicationStatus.ACCEPTED;
    }

    public User currentUser() {
        return currentUser.requireNonAdmin();
    }
}