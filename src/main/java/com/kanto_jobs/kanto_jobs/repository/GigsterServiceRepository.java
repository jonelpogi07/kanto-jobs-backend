package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.GigsterService;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface GigsterServiceRepository extends JpaRepository<GigsterService, Long> {
    List<GigsterService> findByOwnerIdOrderBySortOrderAscIdAsc(Long ownerId);
    List<GigsterService> findByOwnerIdInAndIsActiveTrueOrderBySortOrderAscIdAsc(Collection<Long> ownerIds);
    Optional<GigsterService> findByIdAndOwnerId(Long id, Long ownerId);
}
