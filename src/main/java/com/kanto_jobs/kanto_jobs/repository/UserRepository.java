package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.Role;
import com.kanto_jobs.kanto_jobs.domain.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByPhone(String phone);
    boolean existsByPhoneAndIdNot(String phone, Long id);
    boolean existsByEmail(String email);

    long countByEnabledTrue();
    long countByEnabledFalse();
    long countByGigCoinsGreaterThan(Integer gigCoins);

    @Query("SELECT COUNT(u) FROM User u WHERE COALESCE(u.gigCoins, 0) = 0")
    long countUsersWithZeroGigCoins();

    @Query("SELECT COALESCE(SUM(u.gigCoins), 0) FROM User u")
    Long sumGigCoins();

    @Query("SELECT u.barangay, u.city, COUNT(u) FROM User u " +
           "WHERE u.barangay IS NOT NULL AND u.barangay <> '' " +
           "GROUP BY u.barangay, u.city ORDER BY COUNT(u) DESC")
    List<Object[]> topBarangayUserCounts();

    @Query("SELECT u FROM User u WHERE " +
           "(:q = '' OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "  OR LOWER(u.firstName) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "  OR LOWER(u.lastName) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "  OR LOWER(TRIM(u.barangay)) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "  OR LOWER(TRIM(u.city)) LIKE LOWER(CONCAT('%', :q, '%'))) " +
           "AND (:role IS NULL OR u.role = :role) " +
           "AND (:enabled IS NULL OR u.enabled = :enabled) " +
           "AND (:activity = 'ALL' " +
           "  OR (:activity = 'CLIENTS' AND u.role = com.kanto_jobs.kanto_jobs.domain.Role.USER " +
           "      AND EXISTS (SELECT j.id FROM JobPost j WHERE j.poster.id = u.id)) " +
           "  OR (:activity = 'GIGSTERS' AND u.role = com.kanto_jobs.kanto_jobs.domain.Role.USER " +
           "      AND (EXISTS (SELECT a.id FROM Application a WHERE a.applicant.id = u.id) " +
           "      OR COALESCE(u.completedGigs, 0) > 0))) " +
           "AND (:hasGigCoins = false OR u.gigCoins > 0) " +
           "AND (:zeroGigCoins = false OR COALESCE(u.gigCoins, 0) = 0) " +
           "AND (:hasStartDate = false OR u.createdAt >= :startDate) " +
           "AND (:hasEndDate = false OR u.createdAt < :endDate)")
    Page<User> searchAllForAdmin(@Param("q") String q,
                                 @Param("role") Role role,
                                 @Param("enabled") Boolean enabled,
                                 @Param("activity") String activity,
                                 @Param("hasGigCoins") boolean hasGigCoins,
                                 @Param("zeroGigCoins") boolean zeroGigCoins,
                                 @Param("hasStartDate") boolean hasStartDate,
                                 @Param("startDate") LocalDateTime startDate,
                                 @Param("hasEndDate") boolean hasEndDate,
                                 @Param("endDate") LocalDateTime endDate,
                                 Pageable pageable);

    @Query("SELECT u FROM User u WHERE LOWER(TRIM(u.barangay)) = LOWER(TRIM(:barangay)) " +
           "AND (LOWER(TRIM(u.city)) = LOWER(TRIM(:city)) " +
           "     OR LOWER(TRIM(u.city)) LIKE CONCAT(LOWER(TRIM(:city)), '%') " +
           "     OR LOWER(TRIM(:city)) LIKE CONCAT(LOWER(TRIM(u.city)), '%')) " +
           "AND u.id <> :currentUserId")
    List<User> findNearbyByBarangayAndCity(@Param("barangay") String barangay,
                                           @Param("city") String city,
                                           @Param("currentUserId") Long currentUserId);
}