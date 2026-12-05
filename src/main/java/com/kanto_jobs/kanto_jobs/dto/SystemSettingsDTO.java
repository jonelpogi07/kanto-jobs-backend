package com.kanto_jobs.kanto_jobs.dto;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class SystemSettingsDTO {
    int newAccountFreeGigCoins;
    int standardGigPostCost;
    int standardScreeningUnlockCost;
    boolean merchantsEnabled;
    boolean servicesEnabled;
    LocalDateTime updatedAt;
    String updatedBy;
}
