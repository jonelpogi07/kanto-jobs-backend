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
public class CreateMerchantOrderRequest {
    @NotNull private Long merchantId;
    @NotEmpty @Valid private List<CreateOrderItemRequest> items;
    /** The rider fee offered; it is never part of the order amount. */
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
    @NotBlank @Size(max = 100) private String referenceNumber;
    @NotBlank @Size(max = 1000) private String proofUrl;
    @NotBlank @Size(max = 30) private String clientGcashNumber;
}
