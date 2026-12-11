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

    Optional<MerchantOrder> findByGigId(Long gigId);

    @Query("SELECT COUNT(o) > 0 FROM MerchantOrder o WHERE LOWER(o.referenceNumber) = LOWER(:ref) AND o.status NOT IN :statuses")
    boolean existsByReferenceNumberAndStatusNotIn(@Param("ref") String ref,
                                                  @Param("statuses") Collection<MerchantOrderStatus> statuses);

    @Query("SELECT COALESCE(SUM(o.feeGigCoins), 0) FROM MerchantOrder o WHERE o.merchant.id = :merchantId "
            + "AND o.status NOT IN (com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus.DELIVERED, "
            + "com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus.CANCELLED, "
            + "com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus.EXPIRED)")
    long sumOpenFees(@Param("merchantId") Long merchantId);

    /** Orders still in flight for this client or for this merchant owner. Blocks account deletion. */
    @Query("SELECT COUNT(o) > 0 FROM MerchantOrder o WHERE (o.client.id = :userId OR o.merchant.owner.id = :userId) "
            + "AND o.status IN :statuses")
    boolean existsActiveForUser(@Param("userId") Long userId,
                                @Param("statuses") Collection<MerchantOrderStatus> statuses);

    Page<MerchantOrder> findByClientIdOrderByCreatedAtDesc(Long clientId, Pageable p);

    Page<MerchantOrder> findByMerchantIdAndStatusNotOrderByCreatedAtDesc(Long merchantId, MerchantOrderStatus excluded, Pageable p);

    Page<MerchantOrder> findByStatusOrderByCreatedAtAsc(MerchantOrderStatus s, Pageable p);

    Page<MerchantOrder> findByRefundStatusOrderByUpdatedAtAsc(OrderRefundStatus s, Pageable p);

    Page<MerchantOrder> findByPayoutStatusOrderByUpdatedAtAsc(OrderPayoutStatus s, Pageable p);

    @Query("SELECT o.id FROM MerchantOrder o WHERE o.status = com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus.AWAITING_MERCHANT AND o.merchantDeadline < :now")
    List<Long> findMerchantOverdueIds(@Param("now") LocalDateTime now);

    @Query("SELECT o.id FROM MerchantOrder o WHERE o.status = com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus.FINDING_RIDER AND o.riderDeadline < :now")
    List<Long> findRiderOverdueIds(@Param("now") LocalDateTime now);

    @Query("SELECT o.id FROM MerchantOrder o WHERE o.status = com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus.OUT_FOR_DELIVERY AND o.outForDeliveryAt < :cutoff")
    List<Long> findDeliveryOverdueIds(@Param("cutoff") LocalDateTime cutoff);
}
