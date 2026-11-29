package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.ApplicationStatus;
import lombok.*;

import java.util.List;
import java.util.Map;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AdminOverviewDTO {
    // User counts
    private Long totalUsers;
    private Long activeUsers;
    private Long suspendedUsers;

    // Role-based counts
    private Long totalClients;
    private Long totalGigsters;

    // Gig counts by status
    private Long totalGigs;
    private Long openGigs;
    private Long inProgressGigs;
    private Long completedGigs;
    private Long cancelledGigs;
    private Long urgentGigsToday;

    // Application counts
    private Long totalApplications;
    private Map<ApplicationStatus, Long> applicationsByStatus;

    // Financial
    private Long totalGigCoinsInCirculation;
    private Double totalCompletedGigValuePhp;

    // Disputes
    private Long openReportsCount;
    private Long pendingAppealsCount;

    // Geography
    private List<BarangayStatsDTO> topBarangays;
}