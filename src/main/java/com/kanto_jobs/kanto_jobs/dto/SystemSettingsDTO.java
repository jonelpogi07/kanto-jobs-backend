package com.kanto_jobs.kanto_jobs.dto;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class SystemSettingsDTO {
    int newAccountFreeGigCoins;
    int gcashGigCoinsPerPhp;
    int standardGigPostCost;
    int standardScreeningUnlockCost;
    int minGigRate;
    boolean merchantsEnabled;
    boolean servicesEnabled;
    boolean propertiesEnabled;
    boolean tricycleEnabled;
    int tricycleScreeningUnlockCost;
    int tricycleDispatchMinutes;
    double tricycleMaxRadiusKm;
    String gcashQrUrl;
    String displayQrUrl;
    String gcashAccountName;
    String gcashMobileNumber;
    LocalDateTime updatedAt;
    String updatedBy;
}
