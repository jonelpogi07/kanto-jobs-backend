package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class PabiliReceiptRequest {
    @NotBlank @Size(max = 1000) private String receiptUrl;
    @NotNull @Positive private Double actualItemTotal;
}
