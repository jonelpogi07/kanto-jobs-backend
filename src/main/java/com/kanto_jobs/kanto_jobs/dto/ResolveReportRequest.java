package com.kanto_jobs.kanto_jobs.dto;

import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ResolveReportRequest {
    /** Resolution action: REFUND (refund the client's GigCoin) or REJECT (dismiss the report). */
    private String action;
    private String note;
}