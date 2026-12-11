package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JobPostDTO {
    private Long id;
    private String title;
    private String description;
    private JobCategory category;
    private CompensationType compensationType;
    private Double amount;
    private List<PaymentMethod> paymentMethods;
    private String barangay;
    private String city;
    private String landmark;
    private JobTiming timing;
    private LocalDateTime scheduledAt;
    private String estimatedDuration;
    private JobStatus status;
    private UserSummaryDTO poster;
    private Integer applicantCount;
    private Long acceptedApplicationId;
    private List<String> images;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isNegotiable;
    private Boolean reportedByMe;
    private GigSourceType sourceType;
    private GigVisibility visibility;
    private Long targetProviderId;
    private Long targetGigsterId;
    private List<OrderItem> orderItems;
    private Double itemSubtotal;
    private Double serviceFee;
    private Boolean isScreened;
    private Integer screeningUnlockCost;
    private Integer screeningFeePaid;
    private LocalDateTime screeningUnlockedAt;
    private TricycleMode tricycleMode;
    /** Gig pin. Returned only to people who may see pins. */
    private PinDTO location;
    private PinDTO pickup;
    private PinDTO dropoff;
    private DispatchStage dispatchStage;
    private String dispatchTodaName;
    private LocalDateTime dispatchExpiresAt;
    private Double distanceKm;
    private Long merchantOrderId;
    private Integer merchantPrepTimeMin;
    private Integer merchantPrepTimeMax;
}
