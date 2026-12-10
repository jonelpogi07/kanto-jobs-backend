package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.PaymentMethod;
import com.kanto_jobs.kanto_jobs.domain.StayStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
public class AdminStayDTO {
    private Long id;
    private StayStatus status;
    private Long propertyId;
    private String propertyName;
    private Long ownerId;
    private String ownerName;
    private Long guestId;
    private String guestName;
    private String roomTypeName;
    private Integer quantity;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private Double totalPrice;
    private PaymentMethod paymentMethod;
    private String cancelReason;
    private Boolean cancelledByOwner;
    /** GUEST, OWNER or ADMIN when status is CANCELLED, else null. */
    private String cancelledBy;
    private LocalDateTime createdAt;
}
