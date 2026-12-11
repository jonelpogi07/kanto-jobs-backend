package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.MerchantCategory;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class MerchantDTO {
    private Long id;
    private Long ownerId;
    private String name;
    private String tagline;
    private String bannerImage;
    private List<MerchantCategory> categories;
    private String barangay;
    private String city;
    private Boolean isOpen;
    private Boolean isVerified;
    private Boolean isActive;
    private Double ratingAverage;
    private Integer ratingCount;
    private Integer prepTimeMin;
    private Integer prepTimeMax;
    private Integer gigPostCost;
    private String gcashAccountName;
    private String gcashMobileNumber;
    private String gcashQrUrl;
    private Integer completionFeePercent;
    private Double lat;
    private Double lng;
    private Integer screeningUnlockCost;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<MerchantProductDTO> products;
}
