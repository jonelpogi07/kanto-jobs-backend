package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

/** Read side only; the Partner Rider delivery state machine is added on top of this. */
@Service
@RequiredArgsConstructor
public class MerchantOrderService {
    private final MerchantOrderRepository orderRepo;
    private final MerchantRepository merchantRepo;
    private final CurrentUser currentUser;

    @Transactional(readOnly = true)
    public Page<MerchantOrderDTO> mine(int page, int size) {
        User client = currentUser.requireNonAdmin();
        return orderRepo.findByClientIdOrderByCreatedAtDesc(client.getId(), PageRequest.of(page, Math.min(size, 50)))
                .map(o -> toDto(o, client));
    }

    @Transactional(readOnly = true)
    public MerchantOrderDTO get(Long id) {
        User viewer = currentUser.get();
        MerchantOrder o = orderRepo.findById(id).orElseThrow(this::notFound);
        boolean allowed = viewer.getRole() == Role.ADMIN
                || o.getClient().getId().equals(viewer.getId())
                || o.getMerchant().getOwner().getId().equals(viewer.getId());
        if (!allowed) throw notFound();
        return toDto(o, viewer);
    }

    @Transactional(readOnly = true)
    public Page<MerchantOrderDTO> merchantOrders(int page, int size) {
        User owner = currentUser.requireNonAdmin();
        Merchant m = merchantRepo.findByOwnerId(owner.getId()).orElse(null);
        if (m == null) return Page.empty();
        return orderRepo.findByMerchantIdOrderByCreatedAtDesc(m.getId(), PageRequest.of(page, Math.min(size, 50)))
            .map(o -> toDto(o, owner));
    }

    public MerchantOrderDTO toDto(MerchantOrder o, User viewer) {
        Merchant m = o.getMerchant();
        User c = o.getClient();
        String clientName = ((c.getFirstName() == null ? "" : c.getFirstName()) + " "
                + (c.getLastName() == null ? "" : c.getLastName())).trim();
        return MerchantOrderDTO.builder()
                .id(o.getId()).merchantId(m.getId()).merchantName(m.getName())
                .merchantPrepTimeMin(m.getPrepTimeMin()).merchantPrepTimeMax(m.getPrepTimeMax())
                .clientId(c.getId()).clientName(clientName)
                .items(o.getItems() == null ? List.of() : new ArrayList<>(o.getItems()))
                .itemSubtotal(o.getItemSubtotal()).feePercent(o.getFeePercent()).feeGigCoins(o.getFeeGigCoins())
                .paymentMethod(o.getPaymentMethod()).distanceKm(o.getDistanceKm())
                .distanceEstimated(o.getDistanceEstimated()).deliveryFee(o.getDeliveryFee())
                .dropoffLabel(o.getDropoffLabel()).barangay(o.getBarangay()).city(o.getCity()).landmark(o.getLandmark())
                .referenceNumber(o.getReferenceNumber()).proofUrl(o.getProofUrl())
                .status(o.getStatus()).declineReason(o.getDeclineReason())
                .merchantDeadline(o.getMerchantDeadline()).searchStartedAt(o.getSearchStartedAt())
                .riderAcceptedAt(o.getRiderAcceptedAt()).paymentDeadline(o.getPaymentDeadline())
                .paymentSubmittedAt(o.getPaymentSubmittedAt()).paymentConfirmedAt(o.getPaymentConfirmedAt())
                .statusChangedAt(o.getStatusChangedAt()).deliveredAt(o.getDeliveredAt())
                .flaggedAt(o.getFlaggedAt()).flagReason(o.getFlagReason()).notReceivedCount(o.getNotReceivedCount())
                .createdAt(o.getCreatedAt()).updatedAt(o.getUpdatedAt())
                .build();
    }

    private ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"); }
}
