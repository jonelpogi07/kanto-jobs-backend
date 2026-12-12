package com.kanto_jobs.kanto_jobs.dto;

import java.time.LocalDateTime;

public record RiderLocationDTO(double lat, double lng, LocalDateTime updatedAt) {}
