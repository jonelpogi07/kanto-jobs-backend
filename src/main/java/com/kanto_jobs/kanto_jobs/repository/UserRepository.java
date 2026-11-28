package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByPhone(String phone);
    boolean existsByPhoneAndIdNot(String phone, Long id);
    boolean existsByEmail(String email);

    @Query("SELECT u FROM User u WHERE LOWER(TRIM(u.barangay)) = LOWER(TRIM(:barangay)) " +
           "AND (LOWER(TRIM(u.city)) = LOWER(TRIM(:city)) " +
           "     OR LOWER(TRIM(u.city)) LIKE CONCAT(LOWER(TRIM(:city)), '%') " +
           "     OR LOWER(TRIM(:city)) LIKE CONCAT(LOWER(TRIM(u.city)), '%')) " +
           "AND u.id <> :currentUserId")
    List<User> findNearbyByBarangayAndCity(@Param("barangay") String barangay,
                                           @Param("city") String city,
                                           @Param("currentUserId") Long currentUserId);
}