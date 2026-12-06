package com.kanto_jobs.kanto_jobs.mapper;

import com.kanto_jobs.kanto_jobs.domain.Application;
import com.kanto_jobs.kanto_jobs.domain.ApplicationStatus;
import com.kanto_jobs.kanto_jobs.domain.JobPost;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.*;
import java.util.List;

public final class ApplicationMapper {
    private ApplicationMapper() {}

    public static ApplicationDTO toDto(Application a) {
        User u = a.getApplicant();
        ApplicantDTO app = new ApplicantDTO();
        app.setId(u.getId());
        app.setFullName(((u.getFirstName() == null ? "" : u.getFirstName()) + " " + (u.getLastName() == null ? "" : u.getLastName())).trim());
        app.setAvatarUrl(u.getProfileImage());
        app.setBarangay(u.getBarangay());
        app.setCity(u.getCity());
        app.setPhoneVerified(Boolean.TRUE.equals(u.getPhoneVerified()));
        app.setRatingAverage(0.0);
        app.setRatingCount(0);
        app.setCompletedGigs(u.getCompletedGigs() != null ? u.getCompletedGigs() : 0);
        app.setSkills(u.getSkills() != null ? u.getSkills() : List.of());

        JobPostDTO job = null;
        JobPost jp = a.getJob();
        if (jp != null) {
            job = new JobPostDTO();
            job.setId(jp.getId());
            job.setTitle(jp.getTitle());
            job.setCategory(jp.getCategory());
            job.setCompensationType(jp.getCompensationType());
            job.setAmount(jp.getAmount());
            job.setStatus(jp.getStatus());
            job.setBarangay(jp.getBarangay());
            job.setCity(jp.getCity());
            job.setSourceType(jp.getSourceType());
            job.setVisibility(jp.getVisibility());
            job.setTargetProviderId(jp.getTargetProviderId());
            job.setOrderItems(jp.getOrderItems());
            job.setItemSubtotal(jp.getItemSubtotal());
            job.setServiceFee(jp.getServiceFee());
            job.setIsScreened(Boolean.TRUE.equals(jp.getIsScreened()));
            User poster = jp.getPoster();
            if (poster != null) {
                job.setPoster(UserMapper.toSummary(poster));
            }
        }

        // Contact gating: only show contact info when status is SCREENING or ACCEPTED
        ApplicationStatus status = a.getStatus() != null ? a.getStatus() : ApplicationStatus.PENDING;
        ContactInfoDTO applicantContact = null;
        ContactInfoDTO posterContact = null;
        if (status == ApplicationStatus.SCREENING || status == ApplicationStatus.ACCEPTED) {
            User applicant = a.getApplicant();
            User poster = a.getJob().getPoster();

            applicantContact = new ContactInfoDTO();
            applicantContact.setPhoneNumber(applicant.getPhone());
            applicantContact.setViberNumber(applicant.getViberNumber());
            applicantContact.setMessengerUsername(applicant.getMessengerUsername());

            posterContact = new ContactInfoDTO();
            posterContact.setPhoneNumber(poster.getPhone());
            posterContact.setViberNumber(poster.getViberNumber());
            posterContact.setMessengerUsername(poster.getMessengerUsername());
        }

        return ApplicationDTO.builder()
            .id(a.getId())
            .jobId(a.getJob().getId())
            .job(job)
            .applicant(app)
            .pitch(a.getPitch())
            .quoteAmount(a.getQuoteAmount())
            .status(status)
            .applicantContact(applicantContact)
            .posterContact(posterContact)
            .createdAt(a.getCreatedAt())
            .reportedByMe(a.getReportedByMe() != null && a.getReportedByMe())
            .build();
    }
}