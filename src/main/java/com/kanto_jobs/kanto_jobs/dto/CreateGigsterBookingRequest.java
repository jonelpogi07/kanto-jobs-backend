package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.JobTiming;
import com.kanto_jobs.kanto_jobs.domain.PaymentMethod;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class CreateGigsterBookingRequest {
    @NotNull private Long gigsterId;
    @NotEmpty private List<@NotNull Long> serviceIds;
    @NotEmpty private List<PaymentMethod> paymentMethods;
    @NotBlank private String barangay;
    @NotBlank private String city;
    private String landmark;
    @NotNull private JobTiming timing;
    private LocalDateTime scheduledAt;
    private String estimatedDuration;
    private Boolean isNegotiable;
}
