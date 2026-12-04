package com.kanto_jobs.kanto_jobs.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.domain.MerchantCategory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CreateMerchantRequestTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void acceptsMultipleCategories() throws Exception {
        CreateMerchantRequest request = objectMapper.readValue(
                "{\"name\":\"Shop\",\"categories\":[\"FOOD\",\"BAKERY\"]}",
                CreateMerchantRequest.class);

        assertEquals(List.of(MerchantCategory.FOOD, MerchantCategory.BAKERY), request.getCategories());
    }
}
