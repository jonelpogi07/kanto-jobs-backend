package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CreateChatReportRequest {
    @NotBlank
    @Size(max = 80)
    private String reason;

    @Size(max = 300)
    private String note;
}
