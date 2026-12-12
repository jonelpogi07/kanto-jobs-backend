package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.RiderPaymentMethod;

import java.time.LocalDateTime;

/** One job in a rider's feed. kind is always "DELIVERY" (merchant order). */
public record RiderJobDTO(String kind, Long id, String pickupLabel, double pickupLat, double pickupLng,
                          String dropoffLabel, double distanceToPickupKm, double tripKm, int deliveryFee,
                          double orderTotal, RiderPaymentMethod paymentMethod, LocalDateTime searchStartedAt) {}
