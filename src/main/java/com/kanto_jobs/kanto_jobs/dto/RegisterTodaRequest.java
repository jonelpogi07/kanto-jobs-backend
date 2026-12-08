package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class RegisterTodaRequest {
    @NotBlank @Size(max = 120) private String name;
    @NotBlank @Size(max = 120) private String barangay;
    @NotBlank @Size(max = 120) private String city;
    @NotNull private Double lat;
    @NotNull private Double lng;
    @NotBlank @Size(max = 60) private String ltfrbPermitNumber;
    @NotBlank @Size(max = 1000) private String ltfrbPermitUrl;
    @NotBlank private String licenseNumber;
    @NotBlank @Size(max = 1000) private String licenseUrl;
    @NotBlank private String plateNumber;
    @NotBlank private String bodyNumber;
}
