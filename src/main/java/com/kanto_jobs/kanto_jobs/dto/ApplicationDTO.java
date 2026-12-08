package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.ApplicationStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ApplicationDTO {
    private Long id;
    private Long jobId;
    private JobPostDTO job;
    private ApplicantDTO applicant;
    private String pitch;
    private Double quoteAmount;
    private ApplicationStatus status;
    private ContactInfoDTO applicantContact;
    private ContactInfoDTO posterContact;
    private LocalDateTime createdAt;
    private Boolean reportedByMe;
    /** Price negotiation: quoteAmount is the price currently on the table, offerBy who proposed it. */
    private com.kanto_jobs.kanto_jobs.domain.OfferEntry.Party offerBy;
    private com.kanto_jobs.kanto_jobs.domain.OfferStatus offerStatus;
    private Integer offerRound;
    private Integer maxOfferRounds;
    /** Send back with accept/counter/withdraw so a stale screen cannot act on an older price. */
    private Integer activeOfferId;
    private java.util.List<com.kanto_jobs.kanto_jobs.domain.OfferEntry> offerHistory;
}