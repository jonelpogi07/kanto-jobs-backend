package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class UpdateSystemSettingsRequest {
    @Min(0) @Max(1000)
    private Integer newAccountFreeGigCoins;
    @Min(1) @Max(1000)
    private Integer gcashGigCoinsPerPhp;
    @Min(0) @Max(100)
    private Integer standardGigPostCost;
    @Min(0) @Max(1000)
    private Integer standardScreeningUnlockCost;
    @Min(1) @Max(1000000)
    private Integer minGigRate;
    private Boolean merchantsEnabled;
    private Boolean servicesEnabled;
    private Boolean propertiesEnabled;
    private Boolean tricycleEnabled;
    @Min(10) @Max(1000)
    private Integer tricycleScreeningUnlockCost;
    @Min(1) @Max(30)
    private Integer tricycleDispatchMinutes;
    @jakarta.validation.constraints.DecimalMin("1") @jakarta.validation.constraints.DecimalMax("50")
    private Double tricycleMaxRadiusKm;
    @jakarta.validation.constraints.Size(max = 1000)
    private String gcashQrUrl;
    @jakarta.validation.constraints.Size(max = 1000)
    private String displayQrUrl;
    @jakarta.validation.constraints.Size(max = 200)
    private String gcashAccountName;
    @jakarta.validation.constraints.Size(max = 30)
    private String gcashMobileNumber;
}
