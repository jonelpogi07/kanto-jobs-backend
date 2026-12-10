package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.Property;
import com.kanto_jobs.kanto_jobs.domain.PropertyType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PropertyRepository extends JpaRepository<Property, Long> {
    java.util.List<Property> findByOwnerIdOrderByIdDesc(Long ownerId);

    @Query("SELECT p FROM Property p WHERE " +
            "p.isVerified = true AND p.isActive = true AND p.owner.role <> com.kanto_jobs.kanto_jobs.domain.Role.ADMIN AND " +
            "(:q = '' OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "OR LOWER(COALESCE(p.description, '')) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "AND (:type IS NULL OR p.type = :type) " +
            "AND (:city = '' OR LOWER(TRIM(p.city)) = LOWER(TRIM(:city))) " +
            "AND (:barangay = '' OR LOWER(TRIM(p.barangay)) = LOWER(TRIM(:barangay)))")
    Page<Property> search(@Param("q") String q,
                          @Param("type") PropertyType type,
                          @Param("city") String city,
                          @Param("barangay") String barangay,
                          Pageable pageable);
}
