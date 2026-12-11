package com.kanto_jobs.kanto_jobs.controller;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.ServiceCategory;
import com.kanto_jobs.kanto_jobs.domain.ServiceProvider;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.CreateServiceProviderRequest;
import com.kanto_jobs.kanto_jobs.dto.UpdateServiceProviderRequest;
import com.kanto_jobs.kanto_jobs.repository.ServicePackageRepository;
import com.kanto_jobs.kanto_jobs.repository.ServiceProviderRepository;
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ServiceProviderControllerTest {
    // Spring Boot's default: unknown JSON fields are ignored, not a 400.
    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final ServiceProviderRepository repo = mock(ServiceProviderRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final ServiceProviderController controller = new ServiceProviderController(
            repo, mock(ServicePackageRepository.class), currentUser, mock(SystemSettingsService.class), mock(com.kanto_jobs.kanto_jobs.service.BlockService.class));

    @Test
    void ownerCannotSetGigPostCostOnCreate() throws Exception {
        User owner = User.builder().id(7L).build();
        when(currentUser.requireNonAdmin()).thenReturn(owner);
        when(repo.findByOwnerId(7L)).thenReturn(Optional.empty());
        CreateServiceProviderRequest request = mapper.readValue(
                "{\"name\":\"Fix\",\"category\":\"" + ServiceCategory.values()[0] + "\","
                        + "\"barangay\":\"B\",\"city\":\"C\",\"gigPostCost\":100}",
                CreateServiceProviderRequest.class);

        controller.create(request);

        ArgumentCaptor<ServiceProvider> saved = ArgumentCaptor.forClass(ServiceProvider.class);
        verify(repo).save(saved.capture());
        assertNull(saved.getValue().getGigPostCost());
    }

    @Test
    void ownerEditKeepsAdminGigPostCost() throws Exception {
        User owner = User.builder().id(7L).build();
        ServiceProvider provider = ServiceProvider.builder().id(3L).owner(owner).gigPostCost(5).build();
        when(currentUser.requireNonAdmin()).thenReturn(owner);
        when(repo.findById(3L)).thenReturn(Optional.of(provider));
        when(repo.save(any(ServiceProvider.class))).thenAnswer(i -> i.getArgument(0));
        UpdateServiceProviderRequest request = mapper.readValue(
                "{\"name\":\"Fix\",\"category\":\"" + ServiceCategory.values()[0] + "\","
                        + "\"barangay\":\"B\",\"city\":\"C\",\"isAvailable\":true,\"gigPostCost\":100}",
                UpdateServiceProviderRequest.class);

        controller.update(3L, request);

        assertEquals(5, provider.getGigPostCost());
    }
}
