package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.PaymentMethod;
import com.kanto_jobs.kanto_jobs.domain.StayStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
public class PropertyBookingDTO {
    private Long id;
    private Long roomTypeId;
    private String roomTypeName;
    private Long guestId;
    private String guestName;
    private Integer quantity;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private Integer guests;
    private PaymentMethod paymentMethod;
    private Double totalPrice;
    private StayStatus status;
}
