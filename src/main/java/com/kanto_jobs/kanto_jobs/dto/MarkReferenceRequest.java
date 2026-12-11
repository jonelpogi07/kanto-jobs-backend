package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class MarkReferenceRequest {
    @NotBlank @Size(max = 100) private String reference;
}
