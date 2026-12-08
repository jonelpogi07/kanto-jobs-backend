package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.*;

import java.time.LocalDateTime;

public record TricycleDriverDTO(Long id, Long userId, String userName, String avatarUrl, Long todaId, String todaName,
                                TodaStatus todaStatus, String licenseNumber, String licenseUrl, String plateNumber, String bodyNumber,
                                TricycleDriverStatus status, RejectedBy rejectedBy, String rejectionReason,
                                LocalDateTime createdAt) {
    public static TricycleDriverDTO from(TricycleDriver d) {
        User u = d.getUser();
        String name = ((u.getFirstName() == null ? "" : u.getFirstName()) + " "
                + (u.getLastName() == null ? "" : u.getLastName())).trim();
        return new TricycleDriverDTO(d.getId(), u.getId(), name, u.getProfileImage(), d.getToda().getId(),
                d.getToda().getName(), d.getToda().getStatus(), d.getLicenseNumber(), d.getLicenseUrl(), d.getPlateNumber(), d.getBodyNumber(),
                d.getStatus(), d.getRejectedBy(), d.getRejectionReason(), d.getCreatedAt());
    }
}
