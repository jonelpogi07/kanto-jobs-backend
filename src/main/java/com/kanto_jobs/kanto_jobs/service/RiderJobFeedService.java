package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.RiderJobDTO;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import com.kanto_jobs.kanto_jobs.repository.PabiliOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/** What a rider can take right now (both order kinds) and what they're already carrying. */
@Service
@RequiredArgsConstructor
public class RiderJobFeedService {
    private final MerchantOrderRepository merchantRepo;
    private final PabiliOrderRepository pabiliRepo;
    private final PartnerRiderService riders;
    private final SystemSettingsService settings;
    private final CurrentUser currentUser;

    /** Stores the rider's pin as their last location, then lists open jobs near it, nearest pickup first. */
    @Transactional
    public List<RiderJobDTO> available(double lat, double lng) {
        GeoUtil.requireValidPin(lat, lng, true);
        User user = currentUser.requireNonAdmin();
        PartnerRider rider = riders.requireActiveRider(user);
        if (!Boolean.TRUE.equals(rider.getIsAvailable())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Turn on availability to see jobs");
        }
        riders.updateLocation(lat, lng);
        SystemSettings s = settings.getOrCreate();
        LocalDateTime now = ManilaTime.now();
        double radius = s.getRiderDispatchRadiusKm();
        double dLat = radius / 111.0;
        double dLng = radius / (111.0 * Math.cos(Math.toRadians(lat)));
        double minLat = lat - dLat, maxLat = lat + dLat, minLng = lng - dLng, maxLng = lng + dLng;

        List<RiderJobDTO> out = new ArrayList<>();
        for (MerchantOrder o : merchantRepo.findSearchingInBox(minLat, maxLat, minLng, maxLng)) {
            Merchant m = o.getMerchant();
            if (m.getLat() == null || m.getLng() == null) continue;
            if (isOwn(user, o.getClient()) || isOwn(user, m.getOwner())) continue;
            double d = GeoUtil.haversineKm(lat, lng, m.getLat(), m.getLng());
            if (d <= ringKm(radius, o.getSearchStartedAt(), s.getRiderDispatchExclusiveMinutes(), now)) {
                out.add(merchantJob(o, d));
            }
        }
        for (PabiliOrder o : pabiliRepo.findSearchingInBox(minLat, maxLat, minLng, maxLng)) {
            if (o.getPickupLat() == null || o.getPickupLng() == null || isOwn(user, o.getClient())) continue;
            double d = GeoUtil.haversineKm(lat, lng, o.getPickupLat(), o.getPickupLng());
            if (d <= ringKm(radius, o.getSearchStartedAt(), s.getRiderDispatchExclusiveMinutes(), now)) {
                out.add(pabiliJob(o, d));
            }
        }
        out.sort(Comparator.comparingDouble(RiderJobDTO::distanceToPickupKm));
        return out;
    }

    /** The rider's own non-terminal orders, newest change first within each kind. */
    @Transactional(readOnly = true)
    public List<RiderJobDTO> active() {
        PartnerRider rider = riders.requireActiveRider(currentUser.requireNonAdmin());
        List<RiderJobDTO> out = new ArrayList<>();
        for (MerchantOrder o : merchantRepo.findForRider(rider.getId(), MerchantOrderService.ACTIVE_WITH_RIDER)) {
            Merchant m = o.getMerchant();
            out.add(merchantJob(o, fromRider(rider, m.getLat(), m.getLng())));
        }
        for (PabiliOrder o : pabiliRepo.findForRider(rider.getId(), PabiliOrderService.ACTIVE_WITH_RIDER)) {
            out.add(pabiliJob(o, fromRider(rider, o.getPickupLat(), o.getPickupLng())));
        }
        return out;
    }

    /** Exclusive window: only the 2 km ring; afterwards the full dispatch radius. */
    static double ringKm(double radius, LocalDateTime searchStartedAt, int exclusiveMinutes, LocalDateTime now) {
        boolean exclusive = searchStartedAt != null && now.isBefore(searchStartedAt.plusMinutes(exclusiveMinutes));
        return exclusive ? Math.min(RiderDispatchNotifier.EXCLUSIVE_RING_KM, radius) : radius;
    }

    private static boolean isOwn(User rider, User other) { return other != null && other.getId().equals(rider.getId()); }

    private static double fromRider(PartnerRider r, Double lat, Double lng) {
        if (r.getLastLat() == null || r.getLastLng() == null || lat == null || lng == null) return 0;
        return GeoUtil.haversineKm(r.getLastLat(), r.getLastLng(), lat, lng);
    }

    private static RiderJobDTO merchantJob(MerchantOrder o, double distanceToPickupKm) {
        Merchant m = o.getMerchant();
        int fee = o.getDeliveryFee() == null ? 0 : o.getDeliveryFee();
        double items = o.getItemSubtotal() == null ? 0 : o.getItemSubtotal();
        return new RiderJobDTO("DELIVERY", o.getId(), m.getName(), m.getLat() == null ? 0 : m.getLat(),
                m.getLng() == null ? 0 : m.getLng(), o.getDropoffLabel(), distanceToPickupKm,
                o.getDistanceKm() == null ? 0 : o.getDistanceKm(), fee, items + fee, o.getPaymentMethod(), o.getSearchStartedAt());
    }

    private static RiderJobDTO pabiliJob(PabiliOrder o, double distanceToPickupKm) {
        int fee = o.getDeliveryFee() == null ? 0 : o.getDeliveryFee();
        double budget = o.getEstimatedBudget() == null ? 0 : o.getEstimatedBudget();
        return new RiderJobDTO("PABILI", o.getId(), o.getPickupLabel(), o.getPickupLat() == null ? 0 : o.getPickupLat(),
                o.getPickupLng() == null ? 0 : o.getPickupLng(), o.getDropoffLabel(), distanceToPickupKm,
                o.getDistanceKm() == null ? 0 : o.getDistanceKm(), fee, budget + fee, o.getPaymentMethod(), o.getSearchStartedAt());
    }
}
