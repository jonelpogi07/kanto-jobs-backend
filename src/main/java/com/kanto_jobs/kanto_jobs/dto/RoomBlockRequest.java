package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class RoomBlockRequest {
    @NotNull private LocalDate startDate;
    @NotNull private LocalDate endDate;
    @NotNull @Min(1) private Integer units;
    @Size(max = 500) private String note;
}
