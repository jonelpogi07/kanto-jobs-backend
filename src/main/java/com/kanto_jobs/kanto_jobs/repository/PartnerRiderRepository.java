package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.PartnerRider;
import com.kanto_jobs.kanto_jobs.domain.PartnerRiderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PartnerRiderRepository extends JpaRepository<PartnerRider, Long> {
    Optional<PartnerRider> findByUserId(Long userId);
    Page<PartnerRider> findByStatus(PartnerRiderStatus status, Pageable pageable);
    /** Riders with a known location; the service filters by distance. */
    List<PartnerRider> findByStatusAndLastLatIsNotNullAndLastLngIsNotNull(PartnerRiderStatus status);
}
