package com.kanto_jobs.kanto_jobs.service;

/** Lets rider accounts release a rider's not-yet-paid orders without depending on order code. */
public interface RiderOrderReleaser {
    void releasePrePayment(Long riderId);
}
