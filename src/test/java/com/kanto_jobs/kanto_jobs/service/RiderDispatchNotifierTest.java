package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.PartnerRiderRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RiderDispatchNotifierTest {
    private final PartnerRiderRepository riders = mock(PartnerRiderRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final RiderDispatchNotifier notifier = new RiderDispatchNotifier(riders, notifications);

    private PartnerRider riderAt(long userId, double lat) {
        return PartnerRider.builder().id(userId).user(User.builder().id(userId).build()).lastLat(lat).lastLng(121.0).build();
    }

    @Test
    void pushesOnlyToRidersInsideTwoKmAndNeverToTheClient() {
        PartnerRider near = riderAt(1, 14.5 + 1.0 / 111.195), far = riderAt(2, 14.5 + 3.0 / 111.195), client = riderAt(9, 14.5);
        when(riders.findAvailableInBox(anyDouble(), anyDouble(), anyDouble(), anyDouble())).thenReturn(List.of(near, far, client));
        PabiliOrder o = PabiliOrder.builder().id(60L).client(User.builder().id(9L).build()).pickupLat(14.5).pickupLng(121.0)
            .pickupLabel("Mercury Drug").deliveryFee(39).searchStartedAt(ManilaTime.now()).build();
        notifier.dispatch(o);
        verify(notifications, times(1)).notify(any(), isNull(), eq(NotificationType.RIDER_JOB), anyString(), anyString(),
            eq("/rider"), startsWith("rider-job:PABILI:60:"));
        verify(notifications).notify(eq(near.getUser()), any(), any(), any(), any(), any(), any());
    }
}
