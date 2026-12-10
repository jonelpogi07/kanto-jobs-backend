package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.StayBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface StayBookingRepository extends JpaRepository<StayBooking, Long> {
    // Nights are [checkIn, checkOut): checkOut is exclusive, so back-to-back stays do not overlap.
    @Query("SELECT b FROM StayBooking b WHERE b.roomType.id = :roomTypeId " +
            "AND b.status IN (com.kanto_jobs.kanto_jobs.domain.StayStatus.CONFIRMED, com.kanto_jobs.kanto_jobs.domain.StayStatus.CHECKED_IN) " +
            "AND b.checkIn < :checkOut AND b.checkOut > :checkIn")
    List<StayBooking> findHolding(@Param("roomTypeId") Long roomTypeId,
                                  @Param("checkIn") LocalDate checkIn,
                                  @Param("checkOut") LocalDate checkOut);

    boolean existsByPropertyId(Long propertyId);

    boolean existsByRoomTypeId(Long roomTypeId);

    List<StayBooking> findByPropertyIdOrderByCheckInDesc(Long propertyId);

    List<StayBooking> findByGuestIdOrderByCheckInDesc(Long guestId);

    List<StayBooking> findByPropertyOwnerIdOrderByCheckInAsc(Long ownerId);

    // "Future" = still holding rooms (CONFIRMED/CHECKED_IN) and not yet checked out.
    @Query("SELECT COUNT(b) > 0 FROM StayBooking b WHERE b.property.id = :propertyId " +
            "AND b.status IN (com.kanto_jobs.kanto_jobs.domain.StayStatus.CONFIRMED, com.kanto_jobs.kanto_jobs.domain.StayStatus.CHECKED_IN) " +
            "AND b.checkOut > :today")
    boolean existsFutureByPropertyId(@Param("propertyId") Long propertyId, @Param("today") LocalDate today);

    @Query("SELECT COUNT(b) > 0 FROM StayBooking b WHERE b.roomType.id = :roomTypeId " +
            "AND b.status IN (com.kanto_jobs.kanto_jobs.domain.StayStatus.CONFIRMED, com.kanto_jobs.kanto_jobs.domain.StayStatus.CHECKED_IN) " +
            "AND b.checkOut > :today")
    boolean existsFutureByRoomTypeId(@Param("roomTypeId") Long roomTypeId, @Param("today") LocalDate today);
}
