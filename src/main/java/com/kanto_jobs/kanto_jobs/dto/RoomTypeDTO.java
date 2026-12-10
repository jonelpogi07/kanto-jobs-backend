package com.kanto_jobs.kanto_jobs.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder(toBuilder = true)
public class RoomTypeDTO {
    private Long id;
    private String name;
    private String description;
    private List<String> photos;
    private Double pricePerNight;
    private Integer maxGuests;
    private Integer unitCount;
    private Boolean isActive;
    /** Null unless the caller supplied dates. */
    private Integer freeUnits;
}
