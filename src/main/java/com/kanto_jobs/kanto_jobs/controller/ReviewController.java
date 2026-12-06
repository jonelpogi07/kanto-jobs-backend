package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.repository.*;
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
    private final CurrentUser currentUser;

    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/jobs/{jobId}/reviews")
    public ReviewDTO create(@PathVariable Long jobId, @jakarta.validation.Valid @RequestBody CreateReviewRequest req) {
        User u = currentUser.get();
        JobPost job = jobRepo.findById(jobId).orElseThrow();
        if (job.getStatus() != JobStatus.COMPLETED) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "You can only review a completed gig");
        }
        User reviewee;
        if (job.getPoster().getId().equals(u.getId())) {
            Application accepted = job.getAcceptedApplicationId() != null
                ? applicationRepo.findById(job.getAcceptedApplicationId()).orElse(null)
                : null;
            if (accepted == null) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "This gig has no accepted gigster to review");
            }
            reviewee = accepted.getApplicant();
        } else {
            boolean accepted = applicationRepo.existsByJobIdAndApplicantIdAndStatusIn(
                jobId, u.getId(), java.util.List.of(ApplicationStatus.ACCEPTED));
            if (!accepted) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Only the client and the accepted gigster can review this gig");
            }
            reviewee = job.getPoster();
        }
        if (reviewRepo.existsByJobIdAndReviewerId(jobId, u.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "You already reviewed this gig");
        }
        Review r = Review.builder().jobId(jobId).reviewer(u).revieweeId(reviewee.getId()).rating(req.getRating()).comment(req.getComment()).build();
        reviewRepo.save(r);
        // Update reviewee's rating aggregation
        updateRatingAggregation(reviewee.getId());
        return toDto(r);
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

    private ReviewDTO toDto(Review r) {
        User u = r.getReviewer();
        UserSummaryDTO reviewer = UserSummaryDTO.builder().id(u.getId())
            .fullName(u.getFirstName()+" "+u.getLastName()).avatarUrl(u.getProfileImage())
            .barangay(u.getBarangay()).city(u.getCity()).phoneVerified(false).ratingAverage(0.0).ratingCount(0).completedGigs(0).build();
        
        return ReviewDTO.builder().id(r.getId()).jobId(r.getJobId()).reviewer(reviewer)
            .revieweeId(r.getRevieweeId()).rating(r.getRating()).comment(r.getComment()).createdAt(r.getCreatedAt()).build();
    }
}