package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PolishGigRequest(
    @NotBlank @Size(max = 500) String title,
    @NotBlank @Size(max = 500) String details
) {}
