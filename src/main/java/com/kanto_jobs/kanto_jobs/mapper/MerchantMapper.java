package com.kanto_jobs.kanto_jobs.mapper;

import com.kanto_jobs.kanto_jobs.domain.Merchant;
import com.kanto_jobs.kanto_jobs.domain.MerchantCategory;
import com.kanto_jobs.kanto_jobs.domain.MerchantProduct;
import com.kanto_jobs.kanto_jobs.dto.MerchantDTO;
import com.kanto_jobs.kanto_jobs.dto.MerchantProductDTO;

import java.util.Comparator;
import java.util.List;

public final class MerchantMapper {
    private MerchantMapper() {}

    public static MerchantDTO toDto(Merchant merchant, boolean includeProducts) {
        List<MerchantProductDTO> products = includeProducts
                ? merchant.getProducts().stream()
                    .sorted(Comparator.comparing(MerchantProduct::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                            .thenComparing(MerchantProduct::getId))
                    .map(MerchantMapper::toProductDto)
                    .toList()
                : List.of();
        List<MerchantCategory> categories = merchant.getCategories() == null
                ? List.of()
                : merchant.getCategories().stream().sorted().toList();
        return MerchantDTO.builder()
                .id(merchant.getId())
                .ownerId(merchant.getOwner().getId())
                .name(merchant.getName())
                .tagline(merchant.getTagline())
                .bannerImage(merchant.getBannerImage())
                .categories(categories)
                .barangay(merchant.getBarangay())
                .city(merchant.getCity())
                .isOpen(merchant.getIsOpen())
                .isVerified(merchant.getIsVerified())
                .isActive(merchant.getIsActive())
                .ratingAverage(merchant.getRatingAverage())
                .ratingCount(merchant.getRatingCount())
                .prepTimeMin(merchant.getPrepTimeMin())
                .prepTimeMax(merchant.getPrepTimeMax())
                .gigPostCost(merchant.getGigPostCost())
                .gcashAccountName(merchant.getGcashAccountName())
                .gcashMobileNumber(merchant.getGcashMobileNumber())
                .gcashQrUrl(merchant.getGcashQrUrl())
                .completionFeePercent(merchant.getCompletionFeePercent())
                .lat(merchant.getLat())
                .lng(merchant.getLng())
                .screeningUnlockCost(merchant.getScreeningUnlockCost())
                .createdAt(merchant.getCreatedAt())
                .updatedAt(merchant.getUpdatedAt())
                .products(products)
                .build();
    }

    public static MerchantProductDTO toProductDto(MerchantProduct product) {
        return MerchantProductDTO.builder()
                .id(product.getId())
                .merchantId(product.getMerchant().getId())
                .name(product.getName())
                .description(product.getDescription())
                .image(product.getImage())
                .price(product.getPrice())
                .inStock(product.getInStock())
                .sortOrder(product.getSortOrder())
                .build();
    }
}
