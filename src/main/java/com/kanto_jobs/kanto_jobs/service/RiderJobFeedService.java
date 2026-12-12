package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.RiderJobDTO;
import com.kanto_jobs.kanto_jobs.repository.MerchantOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What a rider can take right now (merchant deliveries) and what they're already carrying. */
@Service
@RequiredArgsConstructor
public class RiderJobFeedService {
    private final MerchantOrderRepository merchantRepo;
    private final PartnerRiderService riders;
    private final CurrentUser currentUser;

    /**
     * Every open delivery, oldest first; nearest pickup first when the rider's pin is known (then stored as their last location).
     * shortcut: no radius or exclusive-ring filter while there is one rider; restore the box/ring check (see git history) when riders multiply.
     */
    @Transactional
    public List<RiderJobDTO> available(Double lat, Double lng) {
        User user = currentUser.requireNonAdmin();
        PartnerRider rider = riders.requireActiveRider(user);
        if (!Boolean.TRUE.equals(rider.getIsAvailable())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Turn on availability to see jobs");
        }
        boolean located = lat != null && lng != null;
        if (located) {
            GeoUtil.requireValidPin(lat, lng, true);
            riders.updateLocation(lat, lng);
        }

        List<RiderJobDTO> out = new ArrayList<>();
        for (MerchantOrder o : merchantRepo.findSearching()) {
            Merchant m = o.getMerchant();
            if (m.getLat() == null || m.getLng() == null) continue;
            if (isOwn(user, o.getClient()) || isOwn(user, m.getOwner())) continue;
            // 0 km means "unknown" (rider's pin not sent); the app hides the distance then.
            out.add(merchantJob(o, located ? GeoUtil.haversineKm(lat, lng, m.getLat(), m.getLng()) : 0));
        }
        out.sort(Comparator.comparingDouble(RiderJobDTO::distanceToPickupKm)); // stable: ties keep oldest-first
        return out;
    }

    /** The rider's own non-terminal orders, newest change first. */
    @Transactional(readOnly = true)
    public List<RiderJobDTO> active() {
        PartnerRider rider = riders.requireActiveRider(currentUser.requireNonAdmin());
        List<RiderJobDTO> out = new ArrayList<>();
        for (MerchantOrder o : merchantRepo.findForRider(rider.getId(), MerchantOrderService.ACTIVE_WITH_RIDER)) {
            Merchant m = o.getMerchant();
            out.add(merchantJob(o, fromRider(rider, m.getLat(), m.getLng())));
        }
        return out;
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
}
