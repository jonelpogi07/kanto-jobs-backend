package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.CodStatusDTO;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CodPolicyTest {
    private final MerchantOrderRepository repo = mock(MerchantOrderRepository.class);
    private final com.kanto_jobs.kanto_jobs.repository.PabiliOrderRepository pabiliRepo = mock(com.kanto_jobs.kanto_jobs.repository.PabiliOrderRepository.class);
    private final SystemSettingsService settings = mock(SystemSettingsService.class);
    private final CodPolicy policy = new CodPolicy(repo, pabiliRepo, settings);
    private final User client = User.builder().id(9L).build();

    CodPolicyTest() { when(settings.getOrCreate()).thenReturn(SystemSettings.builder().build()); }

    private void delivered(long n) { when(repo.countByClientIdAndStatus(9L, MerchantOrderStatus.DELIVERED)).thenReturn(n); }

    @Test
    void lockedUntilThreeDelivered() {
        delivered(2);
        CodStatusDTO s = policy.status(client, 200);
        assertFalse(s.isUnlocked());
        assertEquals("Complete 1 more paid orders to unlock COD", s.getMessage());
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> policy.requireAllowed(client, 200)).getStatusCode().value());
    }

    @Test
    void unlockedAndWithinCapIsAllowedAtTheCap() {
        delivered(3);
        assertDoesNotThrow(() -> policy.requireAllowed(client, 1000));
        assertNull(policy.status(client, 1000).getMessage());
    }

    @Test
    void overCapSaysSo() {
        delivered(3);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> policy.requireAllowed(client, 1001));
        assertEquals("COD is available for orders up to ₱1,000", e.getReason());
    }

    @Test
    void deliveredPabiliOrdersCountToo() {
        delivered(1);
        when(pabiliRepo.countByClientIdAndStatus(9L, PabiliOrderStatus.DELIVERED)).thenReturn(2L);
        assertTrue(policy.status(client, 200).isUnlocked());
    }

    @Test
    void onlyDeliveredOrdersAreCounted() {
        delivered(0);
        policy.status(client, 1);
        verify(repo).countByClientIdAndStatus(9L, MerchantOrderStatus.DELIVERED);
        verifyNoMoreInteractions(repo);
        // Pabili orders must be counted with the same DELIVERED filter, never a different status.
        verify(pabiliRepo).countByClientIdAndStatus(9L, PabiliOrderStatus.DELIVERED);
        verifyNoMoreInteractions(pabiliRepo);
    }
}
