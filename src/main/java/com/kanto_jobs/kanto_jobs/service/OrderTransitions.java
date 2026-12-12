package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus;
import com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Set;

import static com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus.*;

/** Allowed status moves per order type; every service transition goes through {@link #require}. */
public final class OrderTransitions {
    private OrderTransitions() {}

    public static final Map<MerchantOrderStatus, Set<MerchantOrderStatus>> MERCHANT = Map.of(
        PENDING_MERCHANT, Set.of(SEARCHING_RIDER, REJECTED_BY_MERCHANT, EXPIRED, CANCELLED),
        SEARCHING_RIDER, Set.of(PENDING_PAYMENT, PREPARING, EXPIRED, CANCELLED),
        PENDING_PAYMENT, Set.of(PREPARING, SEARCHING_RIDER, CANCELLED),
        PREPARING, Set.of(READY_FOR_PICKUP),
        READY_FOR_PICKUP, Set.of(PICKED_UP),
        PICKED_UP, Set.of(DELIVERED),
        DELIVERED, Set.of(), REJECTED_BY_MERCHANT, Set.of(), CANCELLED, Set.of(), EXPIRED, Set.of());

    public static final Map<PabiliOrderStatus, Set<PabiliOrderStatus>> PABILI = Map.of(
        PabiliOrderStatus.SEARCHING_RIDER, Set.of(PabiliOrderStatus.PENDING_PAYMENT, PabiliOrderStatus.BUYING,
            PabiliOrderStatus.EXPIRED, PabiliOrderStatus.CANCELLED),
        PabiliOrderStatus.PENDING_PAYMENT, Set.of(PabiliOrderStatus.BUYING, PabiliOrderStatus.SEARCHING_RIDER,
            PabiliOrderStatus.CANCELLED),
        PabiliOrderStatus.BUYING, Set.of(PabiliOrderStatus.DELIVERING),
        PabiliOrderStatus.DELIVERING, Set.of(PabiliOrderStatus.DELIVERED),
        PabiliOrderStatus.DELIVERED, Set.of(), PabiliOrderStatus.CANCELLED, Set.of(), PabiliOrderStatus.EXPIRED, Set.of());

    public static <S> void require(Map<S, Set<S>> map, S from, S to) {
        if (!map.getOrDefault(from, Set.of()).contains(to)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order can't move from " + from + " to " + to);
        }
    }
}
