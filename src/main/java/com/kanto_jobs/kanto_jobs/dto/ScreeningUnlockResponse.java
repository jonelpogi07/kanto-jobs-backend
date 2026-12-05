package com.kanto_jobs.kanto_jobs.dto;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class ScreeningUnlockResponse {
    JobPostDTO job;
    int currentBalance;
    int screeningFee;
}
