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
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM JobPost j WHERE j.id = :jobId")
    Optional<JobPost> findByIdForUpdate(@Param("jobId") Long jobId);

    List<JobPost> findByPosterId(Long posterId);

    @EntityGraph(attributePaths = {"poster"})
    Page<JobPost> findByPosterId(Long posterId, Pageable pageable);

    long countByStatus(JobStatus status);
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

    @Query("SELECT j FROM JobPost j WHERE j.status = 'OPEN'")
    List<JobPost> findOpenJobs();

    @Query("SELECT j FROM JobPost j WHERE j.status = 'OPEN' " +
           "AND LOWER(TRIM(j.barangay)) = LOWER(TRIM(:barangay)) " +
           "AND LOWER(TRIM(j.city)) = LOWER(TRIM(:city))")
    List<JobPost> findOpenJobsByBarangayAndCity(@Param("barangay") String barangay,
                                                @Param("city") String city);

@Query("SELECT j FROM JobPost j WHERE j.status = com.kanto_jobs.kanto_jobs.domain.JobStatus.OPEN " +
            "AND (:q = '' OR LOWER(j.title) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "OR LOWER(j.description) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "AND (:category IS NULL OR j.category = :category) " +
            "AND (:barangay = '' OR LOWER(TRIM(j.barangay)) = LOWER(TRIM(:barangay))) " +
            "AND (:city = '' OR LOWER(TRIM(j.city)) = LOWER(TRIM(:city))) " +
            "AND (:minPay IS NULL OR j.amount >= :minPay) " +
            "AND (:compensationTypes IS NULL OR j.compensationType IN :compensationTypes) " +
            "AND (j.visibility IS NULL OR j.visibility = com.kanto_jobs.kanto_jobs.domain.GigVisibility.PUBLIC " +
            "  OR :isAdmin = true OR j.poster.id = :viewerId " +
            "  OR (:providerId IS NOT NULL AND j.targetProviderId = :providerId))")
    Page<JobPost> searchOpenJobs(@Param("q") String q,
                                 @Param("category") com.kanto_jobs.kanto_jobs.domain.JobCategory category,
                                 @Param("barangay") String barangay,
                                 @Param("city") String city,
                                 @Param("minPay") Double minPay,
                                 @Param("compensationTypes") List<com.kanto_jobs.kanto_jobs.domain.CompensationType> compensationTypes,
                                 @Param("viewerId") Long viewerId,
                                 @Param("providerId") Long providerId,
                                 @Param("isAdmin") boolean isAdmin,
                                 Pageable pageable);
}