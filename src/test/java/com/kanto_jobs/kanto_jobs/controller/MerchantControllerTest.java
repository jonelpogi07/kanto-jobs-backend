package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.domain.Merchant;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.CreateMerchantRequest;
import com.kanto_jobs.kanto_jobs.dto.UpdateMerchantRequest;
import com.kanto_jobs.kanto_jobs.repository.MerchantProductRepository;
import com.kanto_jobs.kanto_jobs.repository.MerchantRepository;
import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MerchantControllerTest {
    private static final String MSG = "Prep time minimum can't be more than the maximum";

    private final MerchantRepository repo = mock(MerchantRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final MerchantController controller = new MerchantController(
        repo, mock(MerchantProductRepository.class), currentUser, mock(SystemSettingsService.class));

    @Test
    void prepTimeMinAboveMaxIsRefused() {
        User owner = User.builder().id(5L).build();
        when(currentUser.requireNonAdmin()).thenReturn(owner);
        CreateMerchantRequest create = new CreateMerchantRequest();
        create.setPrepTimeMin(60);
        create.setPrepTimeMax(10);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.create(create));
        assertEquals(400, e.getStatusCode().value());
        assertEquals(MSG, e.getReason());

        when(repo.findById(1L)).thenReturn(Optional.of(Merchant.builder().id(1L).owner(owner).build()));
        UpdateMerchantRequest update = new UpdateMerchantRequest();
        update.setPrepTimeMin(60);
        update.setPrepTimeMax(10);
        e = assertThrows(ResponseStatusException.class, () -> controller.update(1L, update));
        assertEquals(400, e.getStatusCode().value());
        assertEquals(MSG, e.getReason());
    }
}
