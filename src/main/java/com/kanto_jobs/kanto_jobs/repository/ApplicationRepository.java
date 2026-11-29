package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.Application;
import com.kanto_jobs.kanto_jobs.domain.ApplicationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

public interface ApplicationRepository extends JpaRepository<Application, Long>, JpaSpecificationExecutor<Application> {
    List<Application> findByJobId(Long jobId);
    List<Application> findByApplicantId(Long applicantId);
    List<Application> findByApplicantIdOrJobPosterId(Long applicantId, Long posterId);

    @EntityGraph(attributePaths = {"job", "applicant", "job.poster"})
    Page<Application> findByJobId(Long jobId, Pageable pageable);

    @EntityGraph(attributePaths = {"job", "applicant", "job.poster"})
    Page<Application> findByApplicantId(Long applicantId, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"job", "applicant", "job.poster"})
    Page<Application> findAll(Specification<Application> spec, Pageable pageable);

    long countByStatus(ApplicationStatus status);

    @Query("SELECT a.status, COUNT(a) FROM Application a GROUP BY a.status")
    List<Object[]> countGroupedByStatus();

    @Query("SELECT COUNT(DISTINCT a.applicant.id) FROM Application a WHERE a.applicant.role = com.kanto_jobs.kanto_jobs.domain.Role.USER")
    long countDistinctGigsters();
}