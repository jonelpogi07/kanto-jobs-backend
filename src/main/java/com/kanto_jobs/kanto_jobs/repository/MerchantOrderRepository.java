package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MerchantOrderRepository extends JpaRepository<MerchantOrder, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM MerchantOrder o WHERE o.id = :id")
    Optional<MerchantOrder> findByIdForUpdate(@Param("id") Long id);

    /** Orders still in flight for this client or for this merchant owner. Blocks account deletion. */
    @Query("SELECT COUNT(o) > 0 FROM MerchantOrder o WHERE (o.client.id = :userId OR o.merchant.owner.id = :userId) "
            + "AND o.status IN :statuses")
    boolean existsActiveForUser(@Param("userId") Long userId,
                                @Param("statuses") Collection<MerchantOrderStatus> statuses);

    Page<MerchantOrder> findByClientIdOrderByCreatedAtDesc(Long clientId, Pageable p);

    Page<MerchantOrder> findByMerchantIdOrderByCreatedAtDesc(Long merchantId, Pageable p);
}
