package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class UpdateSystemSettingsRequest {
    @Min(0) @Max(1000)
    private Integer newAccountFreeGigCoins;
    @Min(0) @Max(100)
    private Integer standardGigPostCost;
    @Min(0) @Max(1000)
    private Integer standardScreeningUnlockCost;
    private Boolean merchantsEnabled;
    private Boolean servicesEnabled;
}
