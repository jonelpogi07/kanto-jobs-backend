package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.repository.*;
import com.kanto_jobs.kanto_jobs.domain.GigSourceType;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewRepository reviewRepo;
    private final UserRepository userRepo;
    private final JobPostRepository jobRepo;
    private final ApplicationRepository applicationRepo;
    private final ServiceProviderRepository serviceProviderRepo;
    private final CurrentUser currentUser;

    /**
     * Unified rating endpoint: rate the counterparty for any completed work item.
     * workType: STANDARD (regular posted gig), INVITE (invited gigster), DIRECT_BOOKING (from-gigster/from-service).
     * workId: the job_post id for STANDARD/DIRECT_BOOKING, the application id for INVITE.
     */
    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/work-items/{workType}/{workId}/rate")
    public ReviewDTO rate(
            @PathVariable Review.WorkType workType,
            @PathVariable Long workId,
            @jakarta.validation.Valid @RequestBody CreateReviewRequest req) {
        User rater = currentUser.requireNonAdmin();
        if (req.getRating() == null || req.getRating() < 1 || req.getRating() > 5) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5");
        }

        Long jobId;
        Long applicationId = null;
        User reviewer;  // the person doing the rating
        User reviewee;  // the person being rated

        if (workType == Review.WorkType.STANDARD) {
            jobId = workId;
            JobPost job = jobRepo.findById(jobId).orElseThrow();
            if (job.getStatus() != JobStatus.COMPLETED) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "You can only rate a completed gig");
            }
            // Determine reviewer/reviewee based on who is rating
            if (job.getPoster().getId().equals(rater.getId())) {
                // Client/poster rating the gigster
                applicationId = job.getAcceptedApplicationId();
                if (applicationId == null) {
                    throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT, "This gig has no accepted gigster to rate");
                }
                Application accepted = applicationRepo.findById(applicationId).orElse(null);
                if (accepted == null) {
                    throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT, "This gig has no accepted gigster to rate");
                }
                reviewer = rater;
                reviewee = accepted.getApplicant();
            } else {
                // Gigster rating the client/poster
                boolean accepted = applicationRepo.existsByJobIdAndApplicantIdAndStatusIn(
                    jobId, rater.getId(), java.util.List.of(ApplicationStatus.ACCEPTED));
                if (!accepted) {
                    throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "Only the client and the accepted gigster can rate this gig");
                }
                reviewer = rater;
                reviewee = job.getPoster();
            }
        } else if (workType == Review.WorkType.INVITE) {
            // workId is the application id
            applicationId = workId;
            Application app = applicationRepo.findById(applicationId).orElseThrow();
            JobPost job = app.getJob();
            if (job.getStatus() != JobStatus.COMPLETED) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "You can only rate a completed gig");
            }
            // INVITE flow: either the poster rates the invited gigster, or the gigster rates the poster
            if (app.getApplicant().getId().equals(rater.getId())) {
                // Gigster rating the poster
                if (app.getStatus() != ApplicationStatus.ACCEPTED) {
                    throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT, "This invitation must be accepted before rating");
                }
                reviewer = rater;
                reviewee = job.getPoster();
            } else if (job.getPoster().getId().equals(rater.getId())) {
                // Poster rating the gigster
                if (app.getStatus() != ApplicationStatus.ACCEPTED) {
                    throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT, "This invitation must be accepted before rating");
                }
                reviewer = rater;
                reviewee = app.getApplicant();
            } else {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Only the client and the invited gigster can rate this gig");
            }
        } else { // DIRECT_BOOKING
            jobId = workId;
            JobPost job = jobRepo.findById(jobId).orElseThrow();
            if (job.getStatus() != JobStatus.COMPLETED) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "You can only rate a completed gig");
            }
            // Direct booking: poster rates gigster (targetGigsterId or targetProviderId owner), gigster rates poster
            if (job.getPoster().getId().equals(rater.getId())) {
                // Poster rating the gigster
                Long gigsterId = job.getTargetGigsterId() != null ? job.getTargetGigsterId() : job.getTargetProviderId();
                if (gigsterId == null) {
                    throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT, "This direct booking has no gigster to rate");
                }
                reviewee = userRepo.findById(gigsterId).orElseThrow();
                reviewer = rater;
            } else {
                // Gigster rating the poster
                boolean isGigster = (job.getTargetGigsterId() != null && job.getTargetGigsterId().equals(rater.getId()))
                    || (job.getTargetProviderId() != null
                        && serviceProviderRepo.existsByIdAndOwnerId(job.getTargetProviderId(), rater.getId()));
                if (!isGigster) {
                    throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "Only the client and the booked gigster can rate this gig");
                }
                reviewer = rater;
                reviewee = job.getPoster();
            }
        }

        // Idempotent: upsert the review
        Review existing = reviewRepo.findByReviewerIdAndWorkTypeAndWorkId(rater.getId(), workType, workId).orElse(null);
        if (existing != null) {
            existing.setRating(req.getRating());
            existing.setComment(req.getComment() != null ? req.getComment() : existing.getComment());
            reviewRepo.save(existing);
        } else {
            Review r = Review.builder()
                .workType(workType)
                .workId(workId)
                .reviewer(reviewer)
                .revieweeId(reviewee.getId())
                .rating(req.getRating())
                .comment(req.getComment())
                .build();
            reviewRepo.save(r);
        }

        // Update reviewee's rating aggregation
        updateRatingAggregation(reviewee.getId());
        return toDto(workType, workId, reviewer, reviewee.getId(), req.getRating(), req.getComment());
    }


    private void updateRatingAggregation(Long userId) {
        List<Review> reviews = reviewRepo.findByRevieweeId(userId);
        if (!reviews.isEmpty()) {
            double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
            int count = reviews.size();
            User u = userRepo.findById(userId).orElse(null);
            if (u != null) {
                u.setRatingAverage(avg);
                u.setRatingCount(count);
                userRepo.save(u);
            }
        }
    }

    private ReviewDTO toDto(Review.WorkType workType, Long workId, User reviewer, Long revieweeId, Integer rating, String comment) {
        ReviewDTO dto = ReviewDTO.builder()
            .workType(workType)
            .workId(workId)
            .reviewer(UserSummaryDTO.builder()
                .id(reviewer.getId())
                .fullName((reviewer.getFirstName() != null ? reviewer.getFirstName() : "") + " " + (reviewer.getLastName() != null ? reviewer.getLastName() : "").trim())
                .avatarUrl(reviewer.getProfileImage())
                .barangay(reviewer.getBarangay())
                .city(reviewer.getCity())
                .phoneVerified(false)
                .ratingAverage(0.0)
                .ratingCount(0)
                .completedGigs(0)
                .build())
            .revieweeId(revieweeId)
            .rating(rating)
            .comment(comment)
            .createdAt(java.time.LocalDateTime.now())
            .build();
        return dto;
    }

    /** Legacy endpoint kept for backward compatibility; delegates to the unified endpoint. */
    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/jobs/{jobId}/reviews")
    public ReviewDTO createLegacy(@PathVariable Long jobId, @jakarta.validation.Valid @RequestBody CreateReviewRequest req) {
        JobPost job = jobRepo.findById(jobId).orElseThrow();
        // Determine workType: STANDARD for regular gigs, DIRECT_BOOKING for direct bookings
        Review.WorkType workType = (job.getSourceType() == GigSourceType.SERVICE || job.getTargetGigsterId() != null || job.getTargetProviderId() != null)
            ? Review.WorkType.DIRECT_BOOKING
            : Review.WorkType.STANDARD;
        // Delegate to the unified endpoint
        return rate(workType, jobId, req);
    }
}