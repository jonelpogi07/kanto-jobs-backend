package com.kanto_jobs.kanto_jobs.dto;

import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NearbyGigsterDTO {
    private Long id;
    private String fullName;
    private String avatarUrl;
    private String bio;
    private String barangay;
    private String city;
    private Double ratingAverage;
    private Integer ratingCount;
    private Integer completedGigs;
    private Boolean phoneVerified;
    private java.util.List<String> skills;
    private java.util.List<String> availableDays;
    private com.kanto_jobs.kanto_jobs.domain.GigsterRateType rateType;
    private Boolean isNegotiable;
    private java.util.List<GigsterServiceDTO> services;
    /** Straight-line km from the search centre. Null when the search fell back to barangay text. */
    private Double distanceKm;
}
