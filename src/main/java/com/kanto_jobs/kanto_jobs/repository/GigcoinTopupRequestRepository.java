package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.GigcoinTopupRequest;
import com.kanto_jobs.kanto_jobs.domain.TopupStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface GigcoinTopupRequestRepository extends JpaRepository<GigcoinTopupRequest, Long> {
    Optional<GigcoinTopupRequest> findById(Long id);

    @Query("SELECT t FROM GigcoinTopupRequest t WHERE t.user.id = :userId ORDER BY t.createdAt DESC, t.id DESC")
    List<GigcoinTopupRequest> findByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId);

    @Query("SELECT t FROM GigcoinTopupRequest t WHERE (:status = 'ALL' OR t.status = :status) ORDER BY t.createdAt DESC, t.id DESC")
    Page<GigcoinTopupRequest> findByStatus(@Param("status") TopupStatus status, Pageable pageable);

    boolean existsByUserIdAndReferenceNumberAndStatusIn(@Param("userId") Long userId,
                                                        @Param("referenceNumber") String referenceNumber,
                                                        List<TopupStatus> statuses);
}
