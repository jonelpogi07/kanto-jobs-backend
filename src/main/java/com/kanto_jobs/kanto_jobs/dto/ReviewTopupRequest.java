package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class ReviewTopupRequest {
    @Size(max = 1000)
    private String note;
}
