package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.MerchantProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MerchantProductRepository extends JpaRepository<MerchantProduct, Long> {
    long countByMerchantId(Long merchantId);
    List<MerchantProduct> findByMerchantIdOrderBySortOrderAscIdAsc(Long merchantId);
    Optional<MerchantProduct> findByIdAndMerchantId(Long id, Long merchantId);
}
