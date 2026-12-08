package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.TricycleDriver;
import com.kanto_jobs.kanto_jobs.domain.TricycleDriverStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TricycleDriverRepository extends JpaRepository<TricycleDriver, Long> {
    Optional<TricycleDriver> findByUserId(Long userId);
    Page<TricycleDriver> findByTodaIdAndStatus(Long todaId, TricycleDriverStatus status, Pageable pageable);
    Page<TricycleDriver> findByTodaId(Long todaId, Pageable pageable);
    boolean existsByTodaIdAndBodyNumberAndStatusNotAndIdNot(Long todaId, String bodyNumber, TricycleDriverStatus status, Long id);
    boolean existsByPlateNumberAndStatusNotAndIdNot(String plateNumber, TricycleDriverStatus status, Long id);
    Page<TricycleDriver> findByStatus(TricycleDriverStatus status, Pageable pageable);
    long countByStatus(TricycleDriverStatus status);
}
