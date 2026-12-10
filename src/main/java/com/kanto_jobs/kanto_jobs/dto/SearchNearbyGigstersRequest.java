package com.kanto_jobs.kanto_jobs.dto;

import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SearchNearbyGigstersRequest {
    /** Gigster skill name, e.g. CLEANING. */
    private String category;
    private String barangay;
    private String city;
    private Boolean anyLocation;
}