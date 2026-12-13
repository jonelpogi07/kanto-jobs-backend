package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus;
import com.kanto_jobs.kanto_jobs.domain.RiderPaymentMethod;

import java.time.LocalDateTime;

/** One finished delivery in a rider's history. closedAt = deliveredAt, else statusChangedAt. */
public record RiderHistoryItemDTO(Long id, String merchantName, String pickupLabel, String dropoffLabel,
                                  LocalDateTime closedAt, Integer deliveryFee, Double distanceKm,
                                  RiderPaymentMethod paymentMethod, MerchantOrderStatus status) {}
