package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class DeclineMerchantOrderRequest {
    @NotBlank @Size(max = 500) private String reason;
}
