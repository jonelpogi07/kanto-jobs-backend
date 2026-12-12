package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.RiderJobDTO;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.*;

class RiderJobFeedServiceTest {
    private final MerchantOrderRepository merchantRepo = mock(MerchantOrderRepository.class);
    private final PartnerRiderService riders = mock(PartnerRiderService.class);
    private final SystemSettingsService settings = mock(SystemSettingsService.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final RiderJobFeedService service = new RiderJobFeedService(merchantRepo, riders, settings, currentUser);

    // Rider stands at 14.5000, 121.0000. One degree of latitude is about 111 km.
    private static final double LAT = 14.5, LNG = 121.0;
    private final User riderUser = User.builder().id(31L).role(Role.USER).build();
    private final PartnerRider rider = PartnerRider.builder().id(3L).user(riderUser).isAvailable(true).build();
    private final User client = User.builder().id(9L).role(Role.USER).build();
    private final User owner = User.builder().id(5L).role(Role.USER).build();

    @BeforeEach
    void setUp() {
        when(currentUser.requireNonAdmin()).thenReturn(riderUser);
        when(riders.requireActiveRider(riderUser)).thenReturn(rider);
        when(settings.getOrCreate()).thenReturn(SystemSettings.builder().build());
    }

    private static double northKm(double km) { return LAT + km / 111.195; }

    private MerchantOrder deliveryAt(double km, int searchingMinutes) {
        Merchant m = Merchant.builder().id(1L).owner(owner).name("Ana Store").lat(northKm(km)).lng(LNG).build();
        return MerchantOrder.builder().id(50L).merchant(m).client(client).itemSubtotal(200.0).deliveryFee(49)
            .distanceKm(2.0).dropoffLabel("Home").paymentMethod(RiderPaymentMethod.ONLINE_PAYMENT)
            .status(MerchantOrderStatus.SEARCHING_RIDER)
            .searchStartedAt(ManilaTime.now().minusMinutes(searchingMinutes)).build();
    }

    private List<RiderJobDTO> feed(MerchantOrder m) {
        when(merchantRepo.findSearchingInBox(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
            .thenReturn(m == null ? List.of() : List.of(m));
        return service.available(LAT, LNG);
    }

    @Test
    void threeKmOrderIsHiddenInTheExclusiveWindowThenShown() {
        assertTrue(feed(deliveryAt(3, 1)).isEmpty());
        assertEquals(1, feed(deliveryAt(3, 3)).size());
    }

    @Test
    void oneKmOrderIsVisibleImmediately() {
        assertEquals(1, feed(deliveryAt(1, 0)).size());
    }

    @Test
    void sixKmOrderIsNeverShown() {
        assertTrue(feed(deliveryAt(6, 30)).isEmpty());
    }

    @Test
    void unavailableRiderGets403AndTheirLocationIsNotStored() {
        rider.setIsAvailable(false);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.available(LAT, LNG));
        assertEquals(403, e.getStatusCode().value());
        assertEquals("Turn on availability to see jobs", e.getReason());
        verify(riders, never()).updateLocation(anyDouble(), anyDouble());
    }

    @Test
    void feedStoresTheRidersPinAsTheirLastLocation() {
        feed(null);
        verify(riders).updateLocation(LAT, LNG);
    }

    @Test
    void feedListsOnlyDeliveryJobs() {
        List<RiderJobDTO> jobs = feed(deliveryAt(1.5, 5));
        assertEquals(List.of("DELIVERY"), jobs.stream().map(RiderJobDTO::kind).toList());
        RiderJobDTO delivery = jobs.get(0);
        assertEquals("Ana Store", delivery.pickupLabel());
        assertEquals(249.0, delivery.orderTotal());
        assertEquals(2.0, delivery.tripKm());
    }

    @Test
    void ordersFromTheRidersOwnAccountAreNotOffered() {
        MerchantOrder mine = deliveryAt(1, 5);
        mine.setClient(riderUser);
        assertTrue(feed(mine).isEmpty());
    }

    @Test
    void activeListsTheRidersNonTerminalOrders() {
        rider.setLastLat(LAT);
        rider.setLastLng(LNG);
        when(merchantRepo.findForRider(3L, MerchantOrderService.ACTIVE_WITH_RIDER)).thenReturn(List.of(deliveryAt(1, 5)));
        assertEquals(List.of("DELIVERY"), service.active().stream().map(RiderJobDTO::kind).toList());
    }
}
