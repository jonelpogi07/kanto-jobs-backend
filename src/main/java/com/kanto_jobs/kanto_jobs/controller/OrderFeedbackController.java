package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.dto.CreateReviewRequest;
import com.kanto_jobs.kanto_jobs.dto.CreateTargetReportRequest;
import com.kanto_jobs.kanto_jobs.dto.ReportDTO;
import com.kanto_jobs.kanto_jobs.dto.ReviewDTO;
import com.kanto_jobs.kanto_jobs.service.OrderFeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** Client-side rating and reporting of the rider on delivery and Pabili orders. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class OrderFeedbackController {
    private final OrderFeedbackService feedback;

    @PostMapping("/merchant-orders/{id}/rating")
    public ReviewDTO rateDelivery(@PathVariable Long id, @Valid @RequestBody CreateReviewRequest req) {
        return feedback.rateRider(false, id, req);
    }

    @PostMapping("/pabili-orders/{id}/rating")
    public ReviewDTO ratePabili(@PathVariable Long id, @Valid @RequestBody CreateReviewRequest req) {
        return feedback.rateRider(true, id, req);
    }

    @PostMapping("/merchant-orders/{id}/report")
    public ReportDTO reportDelivery(@PathVariable Long id, @Valid @RequestBody CreateTargetReportRequest req) {
        return feedback.reportRider(false, id, req);
    }

    @PostMapping("/pabili-orders/{id}/report")
    public ReportDTO reportPabili(@PathVariable Long id, @Valid @RequestBody CreateTargetReportRequest req) {
        return feedback.reportRider(true, id, req);
    }
}
