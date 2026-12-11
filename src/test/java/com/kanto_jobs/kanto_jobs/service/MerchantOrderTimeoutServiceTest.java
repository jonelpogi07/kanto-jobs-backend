package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MerchantOrderTimeoutServiceTest {
    private final MerchantOrderRepository repo = mock(MerchantOrderRepository.class);
    private final MerchantOrderService orders = mock(MerchantOrderService.class);
    private final MerchantOrderTimeoutService svc = new MerchantOrderTimeoutService(repo, orders);

    @Test
    void runDispatchesEachTimerToItsServiceMethod() {
        when(repo.findMerchantOverdueIds(any(LocalDateTime.class))).thenReturn(List.of(1L));
        when(repo.findRiderOverdueIds(any(LocalDateTime.class))).thenReturn(List.of(2L));
        when(repo.findDeliveryOverdueIds(any(LocalDateTime.class))).thenReturn(List.of(3L));
        svc.run();
        verify(orders).expireIfMerchantSilent(1L);
        verify(orders).expireIfNoRiderHired(2L);
        verify(orders).autoCompleteIfStale(3L);
    }

    @Test
    void oneFailingOrderDoesNotStopTheRest() {
        when(repo.findMerchantOverdueIds(any(LocalDateTime.class))).thenReturn(List.of(1L, 4L));
        when(repo.findRiderOverdueIds(any(LocalDateTime.class))).thenReturn(List.of(2L));
        when(repo.findDeliveryOverdueIds(any(LocalDateTime.class))).thenReturn(List.of(3L));
        doThrow(new IllegalStateException("boom")).when(orders).expireIfMerchantSilent(1L);
        svc.run();
        verify(orders).expireIfMerchantSilent(4L);
        verify(orders).expireIfNoRiderHired(2L);
        verify(orders).autoCompleteIfStale(3L);
    }
}
