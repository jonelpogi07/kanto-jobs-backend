package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.JobPost;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface JobPostRepository extends JpaRepository<JobPost, Long> {
    List<JobPost> findByPosterId(Long posterId);

    @Query("SELECT j FROM JobPost j WHERE j.status = 'OPEN'")
    List<JobPost> findOpenJobs();

    @Query("SELECT j FROM JobPost j WHERE j.status = 'OPEN' " +
           "AND LOWER(TRIM(j.barangay)) = LOWER(TRIM(:barangay)) " +
           "AND LOWER(TRIM(j.city)) = LOWER(TRIM(:city))")
    List<JobPost> findOpenJobsByBarangayAndCity(@Param("barangay") String barangay,
                                                @Param("city") String city);

    @Query("SELECT j FROM JobPost j WHERE j.status = com.kanto_jobs.kanto_jobs.domain.JobStatus.OPEN " +
           "AND (:q IS NULL OR LOWER(j.title) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "OR LOWER(j.description) LIKE LOWER(CONCAT('%', :q, '%'))) " +
           "AND (:category IS NULL OR j.category = :category) " +
           "AND (:barangay IS NULL OR LOWER(TRIM(j.barangay)) = LOWER(TRIM(:barangay))) " +
           "AND (:city IS NULL OR LOWER(TRIM(j.city)) = LOWER(TRIM(:city)))")
    Page<JobPost> searchOpenJobs(@Param("q") String q,
                                 @Param("category") com.kanto_jobs.kanto_jobs.domain.JobCategory category,
                                 @Param("barangay") String barangay,
                                 @Param("city") String city,
                                 Pageable pageable);
}