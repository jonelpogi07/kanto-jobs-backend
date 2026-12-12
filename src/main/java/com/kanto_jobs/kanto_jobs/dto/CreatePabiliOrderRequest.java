package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.RiderPaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/** Deliver-now only. The fee is quoted server-side from pickup to drop-off. */
@Getter
@Setter
public class CreatePabiliOrderRequest {
    @NotEmpty private List<@NotBlank @Size(max = 300) String> items;
    @NotNull @Positive private Double estimatedBudget;
    @Valid @NotNull private PinDTO pickup;
    @Valid @NotNull private PinDTO dropoff;
    @NotBlank private String barangay;
    @NotBlank private String city;
    private String landmark;
    @Size(max = 500) private String notes;
    @NotNull private RiderPaymentMethod paymentMethod;
}
