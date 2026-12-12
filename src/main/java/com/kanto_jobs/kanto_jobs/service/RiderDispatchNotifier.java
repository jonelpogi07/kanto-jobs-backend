package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.PartnerRiderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Pushes a new open job to available riders in the exclusive 2 km ring. Reads the rider repository directly
 * (not PartnerRiderService) because the rider releaser uses this and PartnerRiderService depends on the releaser.
 */
@Component
@RequiredArgsConstructor
public class RiderDispatchNotifier {
    /** Exclusive ring: nearest riders get a head start before the wider radius opens. */
    public static final double EXCLUSIVE_RING_KM = 2.0;

    private final PartnerRiderRepository riders;
    private final NotificationService notifications;

    /** Call whenever an order enters SEARCHING_RIDER (first time or released back). */
    public void dispatch(MerchantOrder o) {
        Merchant m = o.getMerchant();
        if (m.getLat() == null || m.getLng() == null) return;
        push("DELIVERY", o.getId(), m.getName(), m.getLat(), m.getLng(), o.getDeliveryFee(), o.getSearchStartedAt(),
                o.getClient().getId(), m.getOwner().getId());
    }

    public void dispatch(PabiliOrder o) {
        if (o.getPickupLat() == null || o.getPickupLng() == null) return;
        push("PABILI", o.getId(), o.getPickupLabel(), o.getPickupLat(), o.getPickupLng(), o.getDeliveryFee(),
                o.getSearchStartedAt(), o.getClient().getId(), null);
    }

    private void push(String kind, Long id, String pickupLabel, double lat, double lng, Integer fee,
                      java.time.LocalDateTime searchStartedAt, Long clientId, Long ownerId) {
        double dLat = EXCLUSIVE_RING_KM / 111.0;
        double dLng = EXCLUSIVE_RING_KM / (111.0 * Math.cos(Math.toRadians(lat)));
        String title = kind.equals("DELIVERY") ? "New delivery job nearby" : "New pabili job nearby";
        String body = (pickupLabel == null ? "" : pickupLabel.trim()) + (fee == null ? "" : " · ₱" + fee + " fee");
        for (PartnerRider r : riders.findAvailableInBox(lat - dLat, lat + dLat, lng - dLng, lng + dLng)) {
            if (GeoUtil.haversineKm(lat, lng, r.getLastLat(), r.getLastLng()) > EXCLUSIVE_RING_KM) continue;
            Long uid = r.getUser().getId();
            if (Objects.equals(uid, clientId) || Objects.equals(uid, ownerId)) continue;
            // The search start is in the key so a job released back to search notifies again.
            notifications.notify(r.getUser(), null, NotificationType.RIDER_JOB, title, body, "/rider",
                    "rider-job:" + kind + ":" + id + ":" + searchStartedAt);
        }
    }
}
