package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class OrderTransitionsTest {
    private static final MerchantOrderStatus[][] ALLOWED = {
        {PENDING_MERCHANT, SEARCHING_RIDER}, {PENDING_MERCHANT, REJECTED_BY_MERCHANT},
        {PENDING_MERCHANT, EXPIRED}, {PENDING_MERCHANT, CANCELLED},
        {SEARCHING_RIDER, PENDING_PAYMENT}, {SEARCHING_RIDER, PREPARING},
        {SEARCHING_RIDER, EXPIRED}, {SEARCHING_RIDER, CANCELLED},
        {PENDING_PAYMENT, PREPARING}, {PENDING_PAYMENT, SEARCHING_RIDER}, {PENDING_PAYMENT, CANCELLED},
        {PREPARING, READY_FOR_PICKUP}, {READY_FOR_PICKUP, PICKED_UP}, {PICKED_UP, DELIVERED}};

    @Test
    void everySpecTransitionIsAllowed() {
        for (MerchantOrderStatus[] t : ALLOWED) {
            assertDoesNotThrow(() -> OrderTransitions.require(OrderTransitions.MERCHANT, t[0], t[1]), t[0] + "->" + t[1]);
        }
    }

    @Test
    void everythingElseIs409() {
        for (MerchantOrderStatus from : values()) {
            for (MerchantOrderStatus to : values()) {
                boolean listed = java.util.Arrays.stream(ALLOWED).anyMatch(t -> t[0] == from && t[1] == to);
                if (listed) continue;
                ResponseStatusException e = assertThrows(ResponseStatusException.class,
                    () -> OrderTransitions.require(OrderTransitions.MERCHANT, from, to));
                assertEquals(409, e.getStatusCode().value());
            }
        }
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
            () -> OrderTransitions.require(OrderTransitions.MERCHANT, PENDING_MERCHANT, PREPARING));
        assertEquals("This order can't move from PENDING_MERCHANT to PREPARING", e.getReason());
    }

    @Test
    void pabiliMapFollowsTheSpec() {
        var P = com.kanto_jobs.kanto_jobs.domain.PabiliOrderStatus.class;
        var allowed = java.util.Set.of("SEARCHING_RIDER>PENDING_PAYMENT", "SEARCHING_RIDER>BUYING", "SEARCHING_RIDER>EXPIRED",
            "SEARCHING_RIDER>CANCELLED", "PENDING_PAYMENT>BUYING", "PENDING_PAYMENT>SEARCHING_RIDER",
            "PENDING_PAYMENT>CANCELLED", "BUYING>DELIVERING", "DELIVERING>DELIVERED");
        for (var from : P.getEnumConstants()) {
            for (var to : P.getEnumConstants()) {
                if (allowed.contains(from + ">" + to)) {
                    assertDoesNotThrow(() -> OrderTransitions.require(OrderTransitions.PABILI, from, to));
                } else {
                    assertEquals(409, assertThrows(ResponseStatusException.class,
                        () -> OrderTransitions.require(OrderTransitions.PABILI, from, to)).getStatusCode().value(), from + ">" + to);
                }
            }
        }
    }
}
