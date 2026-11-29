package com.kanto_jobs.kanto_jobs.dto;

import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AdjustGigCoinsRequest {
    private Integer amount;
    private String reason;
}