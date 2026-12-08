package com.kanto_jobs.kanto_jobs.dto;

/** Accept, counter or withdraw a price. offerId must match the application's activeOfferId. */
public record OfferActionRequest(Integer offerId, Double amount, String note) {}
