package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.JobTiming;
import com.kanto_jobs.kanto_jobs.domain.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class CreateMerchantGigRequest {
    @NotNull private Long merchantId;
    @NotEmpty @Valid private List<CreateOrderItemRequest> items;
    @NotNull @DecimalMin("0.01") private Double amount;
    @NotEmpty private List<PaymentMethod> paymentMethods;
    @NotBlank private String barangay;
    @NotBlank private String city;
    private String landmark;
    @NotNull private JobTiming timing;
    private LocalDateTime scheduledAt;
    private String estimatedDuration;
    private Boolean isNegotiable;
    @Valid @NotNull private PinDTO dropoff;
}
