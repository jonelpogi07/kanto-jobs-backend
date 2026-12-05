package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class CreateTopupRequest {
    @Min(1)
    private Integer gigcoinsAmount;
    @Min(1)
    private Integer amountPhp;
    @NotBlank
    @Size(max = 100)
    private String referenceNumber;
    @Size(max = 1000)
    private String proofUrl;
}
