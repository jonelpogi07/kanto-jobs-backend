package com.kanto_jobs.kanto_jobs.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class MerchantProductDTO {
    private Long id;
    private Long merchantId;
    private String name;
    private String description;
    private String image;
    private Double price;
    private Boolean inStock;
    private Integer sortOrder;
}
