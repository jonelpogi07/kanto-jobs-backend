package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.JobPost;
import com.kanto_jobs.kanto_jobs.domain.JobStatus;
import com.kanto_jobs.kanto_jobs.domain.JobTiming;
import com.kanto_jobs.kanto_jobs.domain.GigSourceType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;

public interface JobPostRepository extends JpaRepository<JobPost, Long> {
    List<JobPost> findByPosterIdAndStatus(Long posterId, JobStatus status);

    /** Open, non-tricycle gigs whose scheduled time has passed; ExpiredGigService closes these. */
    List<JobPost> findByStatusAndTricycleModeIsNullAndScheduledAtBefore(JobStatus status, LocalDateTime before);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM JobPost j WHERE j.id = :jobId")
    Optional<JobPost> findByIdForUpdate(@Param("jobId") Long jobId);

    @EntityGraph(attributePaths = {"poster"})
    Page<JobPost> findByPosterId(Long posterId, Pageable pageable);
    Page<JobPost> findByPosterIdAndTricycleModeIsNotNull(Long posterId, Pageable pageable);
    Page<JobPost> findByPosterIdAndTricycleModeIsNull(Long posterId, Pageable pageable);
    List<JobPost> findByPosterIdAndTargetGigsterIdAndStatusIn(Long posterId, Long targetGigsterId, java.util.Collection<com.kanto_jobs.kanto_jobs.domain.JobStatus> statuses);

    long countByStatus(JobStatus status);

    boolean existsByPosterIdAndStatusIn(Long posterId, java.util.Collection<JobStatus> statuses);
    long countBySourceType(GigSourceType sourceType);

    @Query("SELECT COUNT(j) FROM JobPost j WHERE j.status = com.kanto_jobs.kanto_jobs.domain.JobStatus.OPEN " +
           "AND j.timing = com.kanto_jobs.kanto_jobs.domain.JobTiming.URGENT AND j.createdAt >= :startOfDay")
    long countUrgentOpenSince(@Param("startOfDay") LocalDateTime startOfDay);

    @Query("SELECT COALESCE(SUM(j.amount), 0) FROM JobPost j WHERE j.status = com.kanto_jobs.kanto_jobs.domain.JobStatus.COMPLETED")
    Double sumCompletedGigValue();

    @Query("SELECT COUNT(DISTINCT j.poster.id) FROM JobPost j WHERE j.poster.role = com.kanto_jobs.kanto_jobs.domain.Role.USER")
    long countDistinctClients();

    @Query("SELECT j.barangay, j.city, COUNT(j) FROM JobPost j " +
           "WHERE j.barangay IS NOT NULL AND j.barangay <> '' " +
           "GROUP BY j.barangay, j.city ORDER BY COUNT(j) DESC")
    List<Object[]> topBarangayGigCounts();

    @Query("SELECT j.barangay, j.city, COUNT(j) FROM JobPost j " +
           "WHERE j.status = com.kanto_jobs.kanto_jobs.domain.JobStatus.COMPLETED " +
           "AND j.barangay IS NOT NULL AND j.barangay <> '' " +
           "GROUP BY j.barangay, j.city")
    List<Object[]> topBarangayCompletedCounts();

    @Query("SELECT j FROM JobPost j WHERE " +
           "(:hasStatus = false OR j.status = :status) " +
           "AND (:q = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "  OR LOWER(j.description) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "  OR LOWER(j.poster.email) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "  OR LOWER(j.poster.firstName) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "  OR LOWER(j.poster.lastName) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "  OR LOWER(CONCAT(COALESCE(j.poster.firstName, ''), ' ', COALESCE(j.poster.lastName, ''))) " +
           "     LIKE LOWER(CONCAT('%', :q, '%'))) " +
           "AND (:barangay = '' OR LOWER(TRIM(j.barangay)) = LOWER(TRIM(:barangay))) " +
           "AND (:city = '' OR LOWER(TRIM(j.city)) = LOWER(TRIM(:city))) " +
           "AND (:urgentToday = false OR (j.status = com.kanto_jobs.kanto_jobs.domain.JobStatus.OPEN " +
           "  AND j.timing = com.kanto_jobs.kanto_jobs.domain.JobTiming.URGENT " +
           "  AND j.createdAt >= :startOfDay)) " +
           "AND (:scheduled = false OR j.timing = com.kanto_jobs.kanto_jobs.domain.JobTiming.SCHEDULED) " +
           "AND (:flexible = false OR j.timing = com.kanto_jobs.kanto_jobs.domain.JobTiming.FLEXIBLE) " +
           "AND (:hasStartDate = false OR j.createdAt >= :startDate) " +
           "AND (:hasEndDate = false OR j.createdAt < :endDate) " +
           "AND (:hasTimeStart = false OR function('to_char', j.createdAt, 'HH24MISS.US') >= :timeStartKey) " +
           "AND (:hasTimeEnd = false OR " +
           "  (:timeEndInclusive = true AND function('to_char', j.createdAt, 'HH24MISS.US') <= :timeEndKey) " +
           "  OR (:timeEndInclusive = false AND function('to_char', j.createdAt, 'HH24MISS.US') < :timeEndKey))")
    Page<JobPost> searchAllForAdmin(@Param("hasStatus") boolean hasStatus,
                                    @Param("status") JobStatus status,
                                    @Param("q") String q,
                                    @Param("barangay") String barangay,
                                    @Param("city") String city,
                                    @Param("urgentToday") boolean urgentToday,
                                    @Param("scheduled") boolean scheduled,
                                    @Param("flexible") boolean flexible,
                                    @Param("startOfDay") LocalDateTime startOfDay,
                                    @Param("hasStartDate") boolean hasStartDate,
                                    @Param("startDate") LocalDateTime startDate,
                                    @Param("hasEndDate") boolean hasEndDate,
                                    @Param("endDate") LocalDateTime endDate,
                                    @Param("hasTimeStart") boolean hasTimeStart,
                                    @Param("timeStartKey") String timeStartKey,
                                    @Param("hasTimeEnd") boolean hasTimeEnd,
                                    @Param("timeEndKey") String timeEndKey,
                                    @Param("timeEndInclusive") boolean timeEndInclusive,
                                    Pageable pageable);

    @EntityGraph(attributePaths = {"poster"})
    @Query("SELECT j FROM JobPost j WHERE j.status = com.kanto_jobs.kanto_jobs.domain.JobStatus.OPEN " +
            "AND j.poster.role <> com.kanto_jobs.kanto_jobs.domain.Role.ADMIN " +
            "AND j.tricycleMode IS NULL " +
            "AND (:q = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "OR LOWER(j.description) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "AND (:category IS NULL OR j.category = :category) " +
            "AND (:barangay = '' OR LOWER(TRIM(j.barangay)) = LOWER(TRIM(:barangay))) " +
            "AND (:city = '' OR LOWER(TRIM(j.city)) = LOWER(TRIM(:city))) " +
            "AND (:minPay IS NULL OR j.amount >= :minPay) " +
            "AND (:compensationTypes IS NULL OR j.compensationType IN :compensationTypes) " +
            "AND (:timings IS NULL OR j.timing IN :timings) " +
            "AND (:negotiableOnly IS NULL OR :negotiableOnly = false OR j.isNegotiable = true) " +
            // A scheduled gig whose time has passed can no longer be done; keep it out of the feed.
            // Written without NOT(...) so a NULL timing or date keeps the gig instead of making the row unknown.
            "AND (j.timing IS NULL OR j.timing <> com.kanto_jobs.kanto_jobs.domain.JobTiming.SCHEDULED " +
            "  OR j.scheduledAt IS NULL OR j.scheduledAt >= :now) " +
            "AND (j.visibility IS NULL OR j.visibility = com.kanto_jobs.kanto_jobs.domain.GigVisibility.PUBLIC " +
            "  OR :isAdmin = true OR j.poster.id = :viewerId " +
            "  OR (:providerId IS NOT NULL AND j.targetProviderId = :providerId))")
    Page<JobPost> searchOpenJobs(@Param("q") String q,
                                 @Param("category") com.kanto_jobs.kanto_jobs.domain.JobCategory category,
                                 @Param("barangay") String barangay,
                                 @Param("city") String city,
                                 @Param("minPay") Double minPay,
                                 @Param("compensationTypes") List<com.kanto_jobs.kanto_jobs.domain.CompensationType> compensationTypes,
                                 @Param("timings") List<com.kanto_jobs.kanto_jobs.domain.JobTiming> timings,
                                 @Param("negotiableOnly") Boolean negotiableOnly,
                                 @Param("now") java.time.LocalDateTime now,
                                 @Param("viewerId") Long viewerId,
                                 @Param("providerId") Long providerId,
                                 @Param("isAdmin") boolean isAdmin,
                                 Pageable pageable);

    @Query("SELECT j.id FROM JobPost j WHERE j.status = com.kanto_jobs.kanto_jobs.domain.JobStatus.OPEN " +
           "AND j.dispatchStage IN (com.kanto_jobs.kanto_jobs.domain.DispatchStage.SEQUENTIAL, com.kanto_jobs.kanto_jobs.domain.DispatchStage.BROADCAST) " +
           "AND j.dispatchExpiresAt < :now")
    List<Long> findDueForDispatch(@Param("now") LocalDateTime now);

    @Query("SELECT j FROM JobPost j WHERE j.status = com.kanto_jobs.kanto_jobs.domain.JobStatus.OPEN " +
           "AND j.tricycleMode IS NOT NULL AND (:mode IS NULL OR j.tricycleMode = :mode) " +
           "AND j.poster.id <> :viewerId " +
           "AND ((j.dispatchStage IN (com.kanto_jobs.kanto_jobs.domain.DispatchStage.SEQUENTIAL, com.kanto_jobs.kanto_jobs.domain.DispatchStage.LOCKED) AND j.dispatchToda.id = :todaId) " +
           "  OR (j.dispatchStage = com.kanto_jobs.kanto_jobs.domain.DispatchStage.BROADCAST AND :todaId MEMBER OF j.attemptedTodaIds)) " +
           "ORDER BY j.dispatchExpiresAt ASC NULLS LAST, j.createdAt DESC")
    Page<JobPost> findTricycleFeed(@Param("todaId") Long todaId,
                                   @Param("mode") com.kanto_jobs.kanto_jobs.domain.TricycleMode mode,
                                   @Param("viewerId") Long viewerId,
                                   Pageable pageable);
}