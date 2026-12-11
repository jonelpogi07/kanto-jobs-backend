package com.kanto_jobs.kanto_jobs.controller;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.domain.Merchant;
import com.kanto_jobs.kanto_jobs.domain.MerchantCategory;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.CreateMerchantRequest;
import com.kanto_jobs.kanto_jobs.dto.UpdateMerchantRequest;
import com.kanto_jobs.kanto_jobs.repository.MerchantProductRepository;
import com.kanto_jobs.kanto_jobs.repository.MerchantRepository;
import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MerchantControllerTest {
    private static final String MSG = "Prep time minimum can't be more than the maximum";

    private final MerchantRepository repo = mock(MerchantRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final MerchantController controller = new MerchantController(
        repo, mock(MerchantProductRepository.class), currentUser, mock(SystemSettingsService.class), mock(com.kanto_jobs.kanto_jobs.service.BlockService.class));
    private final User owner = User.builder().id(5L).build();

    MerchantControllerTest() {
        com.kanto_jobs.kanto_jobs.common.UploadUrl.configure("cloudinary://k:s@demo");
        when(currentUser.requireNonAdmin()).thenReturn(owner);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private static CreateMerchantRequest createRequest(Integer min, Integer max) {
        CreateMerchantRequest r = new CreateMerchantRequest();
        r.setName("Shop");
        r.setCategories(List.of(MerchantCategory.FOOD));
        r.setBarangay("Bamban");
        r.setCity("Tarlac");
        r.setPrepTimeMin(min);
        r.setPrepTimeMax(max);
        return r;
    }

    private static UpdateMerchantRequest updateRequest(Integer min, Integer max) {
        UpdateMerchantRequest r = new UpdateMerchantRequest();
        r.setName("Shop");
        r.setCategories(List.of(MerchantCategory.FOOD));
        r.setBarangay("Bamban");
        r.setCity("Tarlac");
        r.setIsOpen(true);
        r.setPrepTimeMin(min);
        r.setPrepTimeMax(max);
        return r;
    }

    private Merchant stored(User ownedBy, Integer min, Integer max) {
        Merchant m = Merchant.builder().id(1L).owner(ownedBy).prepTimeMin(min).prepTimeMax(max).build();
        when(repo.findById(1L)).thenReturn(Optional.of(m));
        return m;
    }

    private static void assertStatus(int status, String reason, org.junit.jupiter.api.function.Executable call) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, call);
        assertEquals(status, e.getStatusCode().value());
        if (reason != null) assertEquals(reason, e.getReason());
    }

    @Test
    void createPrepTimeMinAboveMaxIsRefused() {
        assertStatus(400, MSG, () -> controller.create(createRequest(60, 10)));
        verify(repo, never()).save(any());
    }

    @Test
    void updatePrepTimeMinAboveMaxIsRefused() {
        stored(owner, 15, 20);
        assertStatus(400, MSG, () -> controller.update(1L, updateRequest(60, 10)));
    }

    @Test
    void updateWithOnlyMinAboveStoredMaxIsRefused() {
        stored(owner, 15, 20);
        assertStatus(400, MSG, () -> controller.update(1L, updateRequest(40, null)));
    }

    @Test
    void updateWithOnlyMaxBelowStoredMinIsRefused() {
        Merchant m = stored(owner, 30, 45);
        assertStatus(400, MSG, () -> controller.update(1L, updateRequest(null, 10)));
        assertEquals(30, m.getPrepTimeMin());
        assertEquals(45, m.getPrepTimeMax());
    }

    @Test
    void equalPrepTimesAreAllowed() {
        assertDoesNotThrow(() -> controller.create(createRequest(20, 20)));
        stored(owner, 15, 20);
        assertDoesNotThrow(() -> controller.update(1L, updateRequest(25, 25)));
    }

    @Test
    void nonOwnerWithBadPrepRangeGetsForbiddenFirst() {
        stored(User.builder().id(99L).build(), 15, 20);
        assertStatus(403, null, () -> controller.update(1L, updateRequest(60, 10)));
    }

    @Test
    void createRefusesNonUploadBanner() {
        CreateMerchantRequest r = createRequest(null, null);
        r.setBannerImage("javascript:alert(1)");
        assertStatus(400, null, () -> controller.create(r));
        verify(repo, never()).save(any());
    }

    @Test
    void createIgnoresPostedGigPostCost() throws Exception {
        CreateMerchantRequest r = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .readValue("{\"name\":\"Shop\",\"categories\":[\"FOOD\"],\"barangay\":\"Bamban\",\"city\":\"Tarlac\",\"gigPostCost\":0}",
                CreateMerchantRequest.class);
        controller.create(r);
        ArgumentCaptor<Merchant> saved = ArgumentCaptor.forClass(Merchant.class);
        verify(repo).save(saved.capture());
        assertNull(saved.getValue().getGigPostCost());
    }

    @Test
    void updateSavesGcashPayoutDetails() {
        stored(owner, 15, 20);
        UpdateMerchantRequest r = updateRequest(15, 20);
        r.setGcashAccountName("Ana Store");
        r.setGcashMobileNumber("09171234567");
        r.setGcashQrUrl("https://res.cloudinary.com/demo/image/upload/qr.png");
        var dto = controller.update(1L, r);
        ArgumentCaptor<Merchant> saved = ArgumentCaptor.forClass(Merchant.class);
        verify(repo).save(saved.capture());
        assertEquals("Ana Store", saved.getValue().getGcashAccountName());
        assertEquals("09171234567", saved.getValue().getGcashMobileNumber());
        assertEquals(r.getGcashQrUrl(), saved.getValue().getGcashQrUrl());
        assertEquals("Ana Store", dto.getGcashAccountName());
        assertEquals("09171234567", dto.getGcashMobileNumber());
        assertEquals(r.getGcashQrUrl(), dto.getGcashQrUrl());
        assertEquals(10, dto.getCompletionFeePercent());
    }
}
