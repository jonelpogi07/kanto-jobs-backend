package com.kanto_jobs.kanto_jobs.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
public class RoomBlockDTO {
    private Long id;
    private Long roomTypeId;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer units;
    private String note;
}
