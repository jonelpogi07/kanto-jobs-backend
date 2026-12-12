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
public class CreateTricycleGigRequest {
    /** A string, not the enum, so retired modes (PABILI, PADELIVER) get a clear 400 instead of a parse error. */
    @NotBlank private String mode;
    @Size(max = 120) private String title;
    @NotBlank @Size(max = 2000) private String description;
    @Valid @NotNull private PinDTO pickup;
    @Valid private PinDTO dropoff;
    private String barangay;
    private String city;
    private String landmark;
    @NotNull private Double amount;
    private Boolean isNegotiable;
    private JobTiming timing;
    private LocalDateTime scheduledAt;
    private List<PaymentMethod> paymentMethods;
    private List<String> images;
    /** Keep the home-side pin as the home pin when the account has none. Null (older apps) means yes. */
    private Boolean saveAsHome;
}
