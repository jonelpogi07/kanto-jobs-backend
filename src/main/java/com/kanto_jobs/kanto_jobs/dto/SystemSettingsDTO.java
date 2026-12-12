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
    int riderBaseFee;
    double riderBaseKm;
    int riderFeePerTenthKm;
    double riderMaxKm;
    int codUnlockOrders;
    int codMaxOrderTotal;
    int merchantResponseMinutes;
    int paymentWindowMinutes;
    int riderSearchMinutes;
    double riderDispatchRadiusKm;
    int riderDispatchExclusiveMinutes;
    int riderMaxActiveOrders;
    int riderConfirmMinutes;
    int riderStaleHours;
    boolean ridersEnabled;
    String gcashQrUrl;
    String displayQrUrl;
    String gcashAccountName;
    String gcashMobileNumber;
    LocalDateTime updatedAt;
    String updatedBy;
}
