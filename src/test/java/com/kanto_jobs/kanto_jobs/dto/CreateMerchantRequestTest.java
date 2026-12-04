package com.kanto_jobs.kanto_jobs.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.domain.MerchantCategory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreateMerchantRequestTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void acceptsMultipleCategoriesAndKeepsFirstAsLegacyCategory() throws Exception {
        CreateMerchantRequest request = objectMapper.readValue(
                "{\"name\":\"Shop\",\"categories\":[\"FOOD\",\"BAKERY\"]}",
                CreateMerchantRequest.class);

        assertEquals(List.of(MerchantCategory.FOOD, MerchantCategory.BAKERY), request.resolvedCategories());
        assertTrue(request.isCategorySelectionValid());
    }

    @Test
    void acceptsLegacySingleCategoryPayload() throws Exception {
        CreateMerchantRequest request = objectMapper.readValue(
                "{\"name\":\"Shop\",\"category\":\"FOOD\"}",
                CreateMerchantRequest.class);

        assertEquals(List.of(MerchantCategory.FOOD), request.resolvedCategories());
    }
}
