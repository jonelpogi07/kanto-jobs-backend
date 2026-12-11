package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.Appeal;
import com.kanto_jobs.kanto_jobs.domain.AppealStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AppealRepository extends JpaRepository<Appeal, Long> {
    Optional<Appeal> findByReportId(Long reportId);

    long countByStatus(AppealStatus status);

    boolean existsByAppellantIdAndStatus(Long appellantId, AppealStatus status);
}