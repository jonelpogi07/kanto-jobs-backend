package com.kanto_jobs.kanto_jobs.mapper;

import com.kanto_jobs.kanto_jobs.domain.ServiceProvider;
import com.kanto_jobs.kanto_jobs.domain.User;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ServiceProviderMapperTest {

    @Test
    void ownerDtoHasBasePinPublicDoesNot() {
        ServiceProvider p = ServiceProvider.builder()
                .owner(User.builder().id(1L).build())
                .lat(15.2)
                .lng(120.5)
                .packages(new ArrayList<>())
                .build();

        assertNull(ServiceProviderMapper.toDto(p, true).getLat());
        assertNull(ServiceProviderMapper.toDto(p, false).getLng());
        assertEquals(15.2, ServiceProviderMapper.toOwnerDto(p).getLat());
        assertEquals(120.5, ServiceProviderMapper.toOwnerDto(p).getLng());
    }
}
