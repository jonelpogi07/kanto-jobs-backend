package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.Toda;
import com.kanto_jobs.kanto_jobs.domain.TodaStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TodaRepository extends JpaRepository<Toda, Long> {
    Optional<Toda> findByPresidentId(Long presidentId);
    List<Toda> findByStatus(TodaStatus status);
    Page<Toda> findByStatus(TodaStatus status, Pageable pageable);
    long countByStatus(TodaStatus status);
    boolean existsByNameIgnoreCaseAndCityIgnoreCaseAndIdNot(String name, String city, Long id);
}
