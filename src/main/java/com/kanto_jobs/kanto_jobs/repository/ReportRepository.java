package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.Report;
import com.kanto_jobs.kanto_jobs.domain.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long>, JpaSpecificationExecutor<Report> {
    List<Report> findByJobId(Long jobId);
    boolean existsByIdAndReporterId(Long reportId, Long reporterId);
    @Query("SELECT r FROM Report r WHERE r.reporter.id = :userId OR r.targetUser.id = :userId")
    Page<Report> findPageForUser(@Param("userId") Long userId, Pageable pageable);
    List<Report> findByReporterIdOrTargetUserId(Long reporterId, Long targetUserId);

    long countByStatus(ReportStatus status);

}