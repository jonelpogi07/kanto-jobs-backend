package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.MerchantOrderDTO;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import com.kanto_jobs.kanto_jobs.repository.MerchantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MerchantOrderServiceTest {
    private final MerchantOrderRepository orderRepo = mock(MerchantOrderRepository.class);
    private final MerchantRepository merchantRepo = mock(MerchantRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final MerchantOrderService service = new MerchantOrderService(orderRepo, merchantRepo, currentUser);

    private final User owner = User.builder().id(5L).role(Role.USER).build();
    private final User client = User.builder().id(9L).role(Role.USER).firstName("Cy").lastName("Client").build();
    private final User stranger = User.builder().id(77L).role(Role.USER).build();
    private final Merchant merchant = Merchant.builder().id(1L).owner(owner).name("Ana Store").build();
    private final MerchantOrder order = MerchantOrder.builder().id(50L).merchant(merchant).client(client)
        .itemSubtotal(455.5).feePercent(10).feeGigCoins(46).deliveryFee(39).distanceKm(1.2)
        .distanceEstimated(true).paymentMethod(RiderPaymentMethod.COD).build();

    @Test
    void newOrderStartsPendingMerchantWithNoReports() {
        assertEquals(MerchantOrderStatus.PENDING_MERCHANT, order.getStatus());
        assertEquals(0, order.getNotReceivedCount());
    }

    @Test
    void clientAndMerchantOwnerCanReadAndStrangerGets404() {
        when(orderRepo.findById(50L)).thenReturn(Optional.of(order));
        for (User ok : List.of(client, owner)) {
            when(currentUser.get()).thenReturn(ok);
            MerchantOrderDTO dto = service.get(50L);
            assertEquals(39, dto.getDeliveryFee());
            assertEquals(RiderPaymentMethod.COD, dto.getPaymentMethod());
            assertTrue(dto.getDistanceEstimated());
            assertEquals("Cy Client", dto.getClientName());
        }
        when(currentUser.get()).thenReturn(stranger);
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.get(50L)).getStatusCode().value());
    }

    @Test
    void mineListsTheClientsOrders() {
        when(currentUser.requireNonAdmin()).thenReturn(client);
        when(orderRepo.findByClientIdOrderByCreatedAtDesc(eq(9L), any())).thenReturn(new PageImpl<>(List.of(order)));
        assertEquals(1, service.mine(0, 20).getTotalElements());
    }

    @Test
    void merchantOrdersShowsEveryStatusToTheOwner() {
        when(currentUser.requireNonAdmin()).thenReturn(owner);
        when(merchantRepo.findByOwnerId(5L)).thenReturn(Optional.of(merchant));
        when(orderRepo.findByMerchantIdOrderByCreatedAtDesc(eq(1L), any())).thenReturn(new PageImpl<>(List.of(order)));
        assertEquals(1, service.merchantOrders(0, 20).getTotalElements());
    }

}
