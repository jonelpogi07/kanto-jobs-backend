package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.PabiliOrder;
import com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus;
import com.kanto_jobs.kanto_jobs.domain.PartnerRider;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PabiliOrderRepository extends JpaRepository<PabiliOrder, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PabiliOrder o WHERE o.id = :id")
    Optional<PabiliOrder> findByIdForUpdate(@Param("id") Long id);

    /** Pabili orders still in flight for this client. Blocks account deletion. */
    @Query("SELECT COUNT(o) > 0 FROM PabiliOrder o WHERE o.client.id = :userId AND o.status IN :statuses")
    boolean existsActiveForUser(@Param("userId") Long userId,
                                @Param("statuses") java.util.Collection<PabiliOrderStatus> statuses);

    Page<PabiliOrder> findByClientIdOrderByCreatedAtDesc(Long clientId, Pageable p);
    Page<PabiliOrder> findByClientIdAndRiderIsNotNullOrderByCreatedAtDesc(Long clientId, Pageable p);
    Page<PabiliOrder> findByRiderUserIdOrderByCreatedAtDesc(Long riderUserId, Pageable p);

    long countByClientIdAndStatus(Long clientId, PabiliOrderStatus status);

    /** Row-locked: a payment submitted while we wait on the lock is re-evaluated by Postgres and drops out of the result. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<PabiliOrder> findByRiderIdAndStatusAndPaymentSubmittedAtIsNull(Long riderId, PabiliOrderStatus status);

    @Query("SELECT COUNT(o) FROM PabiliOrder o WHERE o.rider.id = :riderId AND o.status IN ("
            + "com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.PENDING_PAYMENT, "
            + "com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.BUYING, "
            + "com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.DELIVERING)")
    long countActiveForRider(@Param("riderId") Long riderId);

    /** Open jobs whose pickup pin falls in the box; the feed service narrows by real distance. */
    @Query("SELECT o FROM PabiliOrder o JOIN FETCH o.client "
            + "WHERE o.status = com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.SEARCHING_RIDER AND o.rider IS NULL "
            + "AND o.pickupLat BETWEEN :minLat AND :maxLat AND o.pickupLng BETWEEN :minLng AND :maxLng")
    List<PabiliOrder> findSearchingInBox(@Param("minLat") double minLat, @Param("maxLat") double maxLat,
                                         @Param("minLng") double minLng, @Param("maxLng") double maxLng);

    @Query("SELECT o FROM PabiliOrder o WHERE o.rider.id = :riderId AND o.status IN :statuses ORDER BY o.statusChangedAt DESC")
    List<PabiliOrder> findForRider(@Param("riderId") Long riderId, @Param("statuses") java.util.Collection<PabiliOrderStatus> statuses);

    /** Atomic accept: only one caller can flip a still-open order; 0 rows means someone else won. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE PabiliOrder o SET o.rider = :rider, o.status = :next, o.riderAcceptedAt = :now, "
            + "o.statusChangedAt = :now, o.paymentDeadline = :paymentDeadline "
            + "WHERE o.id = :id AND o.rider IS NULL "
            + "AND o.status = com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.SEARCHING_RIDER")
    int claim(@Param("id") Long id, @Param("rider") PartnerRider rider, @Param("next") PabiliOrderStatus next,
              @Param("paymentDeadline") LocalDateTime paymentDeadline, @Param("now") LocalDateTime now);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PabiliOrder o WHERE o.status = com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.SEARCHING_RIDER AND o.rider IS NULL AND o.searchStartedAt <= :cutoff")
    List<PabiliOrder> findNoRiderForUpdate(@Param("cutoff") LocalDateTime cutoff);

    /** Row-locked so a payment or cancel racing the sweep drops out of the result instead of being overwritten. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PabiliOrder o WHERE o.status = com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.PENDING_PAYMENT AND o.paymentSubmittedAt IS NULL "
            + "AND o.paymentDeadline <= :now")
    List<PabiliOrder> findUnpaidPastDeadlineForUpdate(@Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PabiliOrder o WHERE o.status = com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.SEARCHING_RIDER AND o.rider IS NULL "
            + "AND o.ringWidenedAt IS NULL AND o.searchStartedAt <= :cutoff")
    List<PabiliOrder> findRingDueForUpdate(@Param("cutoff") LocalDateTime cutoff);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE PabiliOrder o SET o.flaggedAt = :now, o.flagReason = :reason, o.updatedAt = :now "
            + "WHERE o.status = com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.PENDING_PAYMENT AND o.paymentSubmittedAt IS NOT NULL "
            + "AND o.paymentSubmittedAt <= :cutoff AND o.flaggedAt IS NULL")
    int flagUnconfirmed(@Param("cutoff") LocalDateTime cutoff, @Param("now") LocalDateTime now, @Param("reason") String reason);

    /** Paid (or COD) and in flight, but nothing has moved for too long. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE PabiliOrder o SET o.flaggedAt = :now, o.flagReason = :reason, o.updatedAt = :now "
            + "WHERE o.status IN (com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.BUYING, com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.DELIVERING) "
            + "AND o.statusChangedAt <= :cutoff AND (o.flagReason IS NULL OR o.flagReason <> :reason)")
    int flagStale(@Param("cutoff") LocalDateTime cutoff, @Param("now") LocalDateTime now, @Param("reason") String reason);

    List<PabiliOrder> findTop100ByFlaggedAtIsNotNullOrderByFlaggedAtDesc();
}
