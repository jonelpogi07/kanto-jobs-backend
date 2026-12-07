package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByRevieweeId(Long revieweeId);
    Page<Review> findByRevieweeId(Long revieweeId, Pageable pageable);
    List<Review> findByWorkTypeAndWorkId(Review.WorkType workType, Long workId);
    Optional<Review> findByReviewerIdAndWorkTypeAndWorkId(Long reviewerId, Review.WorkType workType, Long workId);
    boolean existsByReviewerIdAndWorkTypeAndWorkId(Long reviewerId, Review.WorkType workType, Long workId);
}