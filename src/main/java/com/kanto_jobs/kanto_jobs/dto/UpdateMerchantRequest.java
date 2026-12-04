package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.MerchantCategory;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class UpdateMerchantRequest {
    @NotBlank @Size(max = 120) private String name;
    @Size(max = 500) private String tagline;
    @Size(max = 1000) private String bannerImage;
    private List<@NotNull MerchantCategory> categories;
    private MerchantCategory category;
    @NotBlank @Size(max = 120) private String barangay;
    @NotBlank @Size(max = 120) private String city;
    @NotNull private Boolean isOpen;
    @NotNull @Min(1) @Max(1440) private Integer prepTimeMin;
    @NotNull @Min(1) @Max(1440) private Integer prepTimeMax;
    @Min(0) @Max(100) private Integer gigPostCost;

    @AssertTrue(message = "At least one merchant category is required")
    public boolean isCategorySelectionValid() {
        return (categories != null && !categories.isEmpty()) || category != null;
    }

    public List<MerchantCategory> resolvedCategories() {
        return categories != null && !categories.isEmpty() ? categories : List.of(category);
    }
}
