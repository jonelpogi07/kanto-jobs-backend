package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class TricycleDriverRequest {
    @NotNull private Long todaId;
    @NotBlank private String licenseNumber;
    @NotBlank @Size(max = 1000) private String licenseUrl;
    @NotBlank private String plateNumber;
    @NotBlank private String bodyNumber;
}
