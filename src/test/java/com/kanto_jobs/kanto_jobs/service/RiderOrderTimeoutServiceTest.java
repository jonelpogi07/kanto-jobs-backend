package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import com.kanto_jobs.kanto_jobs.repository.PabiliOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Repository calls are mocked, so the SQL boundaries (inclusive "<=" on the cutoff) are covered by asserting the exact
 * cutoff each rule hands to its status-guarded query: now - configured window, never anything younger.
 */
class RiderOrderTimeoutServiceTest {
    private final MerchantOrderRepository merchantRepo = mock(MerchantOrderRepository.class);
    private final PabiliOrderRepository pabiliRepo = mock(PabiliOrderRepository.class);
    private final SystemSettingsService settings = mock(SystemSettingsService.class);
    private final RiderDispatchNotifier dispatch = mock(RiderDispatchNotifier.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final MerchantOrderService merchantOrders = mock(MerchantOrderService.class);
    private final PabiliOrderService pabiliOrders = mock(PabiliOrderService.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final RiderOrderTimeoutService service = new RiderOrderTimeoutService(merchantRepo, pabiliRepo, settings,
        dispatch, notifications, merchantOrders, pabiliOrders, currentUser);

    private final User client = User.builder().id(9L).build();
    private final PartnerRider rider = PartnerRider.builder().id(3L).user(User.builder().id(31L).build()).build();
    private final Merchant merchant = Merchant.builder().id(1L).owner(User.builder().id(5L).build()).build();

    @BeforeEach
    void setUp() {
        when(settings.getOrCreate()).thenReturn(SystemSettings.builder().build());
        when(merchantRepo.save(any(MerchantOrder.class))).thenAnswer(i -> i.getArgument(0));
        when(pabiliRepo.save(any(PabiliOrder.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static void assertNear(LocalDateTime expected, LocalDateTime actual) {
        assertTrue(Duration.between(expected, actual).abs().toSeconds() < 5, expected + " vs " + actual);
    }

    @Test
    void expireMerchantSilentUsesNowAsTheDeadlineBoundary() {
        when(merchantRepo.expireMerchantSilent(any())).thenReturn(1);
        assertEquals(1, service.expireMerchantSilent());
        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(merchantRepo).expireMerchantSilent(now.capture());
        assertNear(ManilaTime.now(), now.getValue());
    }

    @Test
    void expireNoRiderCutoffIsSearchWindowAgoForBothTypes() {
        service.expireNoRider();
        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(merchantRepo).expireNoRider(cutoff.capture(), now.capture());
        assertEquals(now.getValue().minusMinutes(20), cutoff.getValue());
        verify(pabiliRepo).expireNoRider(eq(cutoff.getValue()), eq(now.getValue()));
    }

    @Test
    void flagUnconfirmedUsesConfirmWindowAndReason() {
        service.flagUnconfirmed();
        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(merchantRepo).flagUnconfirmed(cutoff.capture(), now.capture(), eq("RIDER_NOT_CONFIRMING"));
        assertEquals(now.getValue().minusMinutes(15), cutoff.getValue());
        verify(pabiliRepo).flagUnconfirmed(cutoff.getValue(), now.getValue(), "RIDER_NOT_CONFIRMING");
    }

    @Test
    void flagStaleUsesStaleHoursAndReason() {
        service.flagStale();
        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(merchantRepo).flagStale(cutoff.capture(), now.capture(), eq("RIDER_STALE"));
        assertEquals(now.getValue().minusHours(3), cutoff.getValue());
        verify(pabiliRepo).flagStale(cutoff.getValue(), now.getValue(), "RIDER_STALE");
    }

    @Test
    void releaseUnpaidResetsOrderRepushesRidersAndIsIdempotent() {
        MerchantOrder m = MerchantOrder.builder().id(50L).merchant(merchant).client(client).rider(rider)
            .status(MerchantOrderStatus.PENDING_PAYMENT).paymentDeadline(ManilaTime.now().minusSeconds(1)).build();
        PabiliOrder p = PabiliOrder.builder().id(60L).client(client).rider(rider)
            .status(PabiliOrderStatus.PENDING_PAYMENT).paymentDeadline(ManilaTime.now().minusSeconds(1)).build();
        // Stand-in for the locked query: once released an order no longer matches.
        when(merchantRepo.findUnpaidPastDeadlineForUpdate(any()))
            .thenAnswer(i -> m.getStatus() == MerchantOrderStatus.PENDING_PAYMENT ? List.of(m) : List.of());
        when(pabiliRepo.findUnpaidPastDeadlineForUpdate(any()))
            .thenAnswer(i -> p.getStatus() == PabiliOrderStatus.PENDING_PAYMENT ? List.of(p) : List.of());

        assertEquals(2, service.releaseUnpaid());
        assertEquals(0, service.releaseUnpaid());

        assertEquals(MerchantOrderStatus.SEARCHING_RIDER, m.getStatus());
        assertNull(m.getRider());
        assertNull(m.getPaymentDeadline());
        assertNotNull(m.getSearchStartedAt());
        assertNull(m.getRingWidenedAt());
        assertEquals(PabiliOrderStatus.SEARCHING_RIDER, p.getStatus());
        assertNull(p.getRider());
        verify(dispatch, times(1)).dispatch(m);
        verify(dispatch, times(1)).dispatch(p);
        verify(notifications, times(4)).notify(any(), any(), eq(NotificationType.ORDER), any(), any(), any(), any());
    }

    @Test
    void widenRingPushesOnceAndMarksTheOrder() {
        MerchantOrder m = MerchantOrder.builder().id(50L).merchant(merchant).client(client)
            .status(MerchantOrderStatus.SEARCHING_RIDER).searchStartedAt(ManilaTime.now().minusMinutes(3)).build();
        PabiliOrder p = PabiliOrder.builder().id(60L).client(client)
            .status(PabiliOrderStatus.SEARCHING_RIDER).searchStartedAt(ManilaTime.now().minusMinutes(3)).build();
        when(merchantRepo.findRingDueForUpdate(any())).thenAnswer(i -> m.getRingWidenedAt() == null ? List.of(m) : List.of());
        when(pabiliRepo.findRingDueForUpdate(any())).thenAnswer(i -> p.getRingWidenedAt() == null ? List.of(p) : List.of());

        assertEquals(2, service.widenRing());
        assertEquals(0, service.widenRing());

        assertNotNull(m.getRingWidenedAt());
        assertNotNull(p.getRingWidenedAt());
        verify(dispatch, times(1)).dispatchRing(m, 5.0);
        verify(dispatch, times(1)).dispatchRing(p, 5.0);
        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(merchantRepo, times(2)).findRingDueForUpdate(cutoff.capture());
        assertNear(ManilaTime.now().minusMinutes(2), cutoff.getValue());
    }

    @Test
    void sweepWithNothingDueTouchesNothingAndNeverConfirmsPayment() {
        service.sweep();
        service.sweep();
        verify(merchantRepo, never()).save(any());
        verify(pabiliRepo, never()).save(any());
        verifyNoInteractions(dispatch, notifications);
        verify(merchantRepo, times(2)).expireMerchantSilent(any());
        verify(merchantRepo, times(2)).flagStale(any(), any(), eq("RIDER_STALE"));
    }
}
