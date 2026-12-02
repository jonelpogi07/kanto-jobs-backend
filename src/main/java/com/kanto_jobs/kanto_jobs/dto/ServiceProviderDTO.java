package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.ServiceCategory;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class ServiceProviderDTO {
    private Long id;
    private Long ownerId;
    private String name;
    private String bio;
    private String thumbnailImage;
    private ServiceCategory category;
    private String barangay;
    private String city;
    private Boolean isAvailable;
    private Boolean isVerified;
    private Boolean isActive;
    private Double ratingAverage;
    private Integer ratingCount;
    private String responseTimeEstimate;
    private Double startingRate;
    private Integer gigPostCost;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<ServicePackageDTO> packages;
}
