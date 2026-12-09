package com.kanto_jobs.kanto_jobs.dto;

import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SearchNearbyGigstersRequest {
    /** Gigster skill name, e.g. CLEANING. */
    private String category;
    private String barangay;
    private String city;
    private Boolean anyLocation;
    /** Centre of the search. Defaults to the caller's home pin. */
    private Double lat;
    private Double lng;
    /** Defaults to 1 km on the server and is clamped to [0.5, 20]. */
    private Double radiusKm;
}