package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.*;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class JobCompletionServiceTest {
    private final JobPostRepository jobs = mock(JobPostRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final MerchantRepository merchants = mock(MerchantRepository.class);
    private final GigCoinLedgerService ledger = mock(GigCoinLedgerService.class);
    private final MerchantOrderRepository orders = mock(MerchantOrderRepository.class);
    private final MerchantOrderService orderService = mock(MerchantOrderService.class);
    private final JobCompletionService svc = new JobCompletionService(jobs, users, merchants,
        mock(ServiceProviderRepository.class), ledger, orders, orderService);

    private final User owner = User.builder().id(5L).gigCoins(100).build();
    private final User client = User.builder().id(9L).completedGigs(0).build();
    private final Merchant merchant = Merchant.builder().id(7L).owner(owner).name("Ana Store")
        .completionGigCoinsDeduction(3).build();

    private JobPost gig(Long orderId) {
        JobPost j = JobPost.builder().id(70L).poster(client).status(JobStatus.IN_PROGRESS)
            .sourceType(GigSourceType.MERCHANT).targetProviderId(7L).merchantOrderId(orderId).build();
        when(merchants.findByIdForUpdate(7L)).thenReturn(Optional.of(merchant));
        when(users.findByIdForUpdate(5L)).thenReturn(Optional.of(owner));
        when(users.findByIdForUpdate(9L)).thenReturn(Optional.of(client));
        return j;
    }

    @Test
    void orderGigChargesPercentFee() {
        JobPost j = gig(50L);
        when(orders.findById(50L)).thenReturn(Optional.of(MerchantOrder.builder().id(50L).feeGigCoins(46).build()));
        svc.complete(j, null);
        verify(ledger).debitUser(eq(owner), eq(46), eq(TransactionType.COMPLETION_DEDUCTION_MERCHANT), anyString(), eq(j), eq("system"));
        assertEquals(JobStatus.COMPLETED, j.getStatus());
    }

    @Test
    void legacyMerchantGigChargesFixedDeduction() {
        JobPost j = gig(null);
        svc.complete(j, null);
        verify(ledger).debitUser(eq(owner), eq(3), eq(TransactionType.COMPLETION_DEDUCTION_MERCHANT), anyString(), eq(j), eq("system"));
        verify(orders, never()).findById(any());
    }

    @Test
    void completingOrderGigMarksDelivered() {
        JobPost j = gig(50L);
        when(orders.findById(50L)).thenReturn(Optional.of(MerchantOrder.builder().id(50L).feeGigCoins(46).build()));
        svc.complete(j, null);
        verify(orderService).onDelivered(j, null);
    }

    @Test
    void completingTwiceChargesOnce() {
        JobPost j = gig(null);
        svc.complete(j, null);
        svc.complete(j, null);
        verify(ledger, times(1)).debitUser(any(), anyInt(), any(), anyString(), any(), anyString());
    }
}
