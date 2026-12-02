package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.ServicePackage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ServicePackageRepository extends JpaRepository<ServicePackage, Long> {
    long countByProviderId(Long providerId);
    List<ServicePackage> findByProviderIdOrderBySortOrderAscIdAsc(Long providerId);
    Optional<ServicePackage> findByIdAndProviderId(Long id, Long providerId);
}
