package com.kanto_jobs.kanto_jobs.dto;

/** Earnings = delivery fees of DELIVERED orders only; cancelled = CANCELLED + EXPIRED + REJECTED_BY_MERCHANT. */
public record RiderSummaryDTO(double earnings, long delivered, double km, long cancelled) {}
