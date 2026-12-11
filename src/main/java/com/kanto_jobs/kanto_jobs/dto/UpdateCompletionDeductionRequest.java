package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class UpdateCompletionDeductionRequest {
    @Min(0) @Max(1000)
    private Integer completionGigCoinsDeduction;
    /** Merchants only: percent of the item total charged on delivery. */
    @Min(0) @Max(100)
    private Integer completionFeePercent;
}
