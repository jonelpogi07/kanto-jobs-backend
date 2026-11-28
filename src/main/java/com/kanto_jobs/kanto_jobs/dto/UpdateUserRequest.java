package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.GigsterRateType;
import jakarta.validation.constraints.Null;
import lombok.*;

import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class UpdateUserRequest {
    @Null(message = "Phone number is immutable")
    private String phone;
    private String firstName;
    private String lastName;
    private String barangay;
    private String city;
    private String profileImage;
    private String bio;
    private List<String> skills;
    private List<String> availableDays;
    private GigsterRateType rateType;
    private Boolean isNegotiable;
}