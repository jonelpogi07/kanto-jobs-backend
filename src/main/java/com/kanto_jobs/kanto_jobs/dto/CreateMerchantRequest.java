package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.MerchantCategory;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateMerchantRequest {
    @NotBlank @Size(max = 120) private String name;
    @Size(max = 500) private String tagline;
    @Size(max = 1000) private String bannerImage;
    @NotNull private MerchantCategory category;
    @NotBlank @Size(max = 120) private String barangay;
    @NotBlank @Size(max = 120) private String city;
    private Boolean isOpen;
    @Min(1) @Max(1440) private Integer prepTimeMin;
    @Min(1) @Max(1440) private Integer prepTimeMax;
    @Min(0) @Max(100) private Integer gigPostCost;
}
