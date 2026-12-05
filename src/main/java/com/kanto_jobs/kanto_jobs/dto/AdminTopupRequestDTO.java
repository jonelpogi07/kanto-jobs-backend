package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.TopupStatus;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class AdminTopupRequestDTO {
    Long id;
    Long userId;
    String userName;
    String userEmail;
    String userPhone;
    Integer gigcoinsAmount;
    Integer amountPhp;
    String paymentMethod;
    String referenceNumber;
    String proofUrl;
    TopupStatus status;
    String adminNote;
    String reviewedByName;
    LocalDateTime createdAt;
    LocalDateTime reviewedAt;
}
