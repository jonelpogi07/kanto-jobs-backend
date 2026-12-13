package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.domain.MerchantOrderStatus;
import com.kanto_jobs.kanto_jobs.dto.RiderHistoryItemDTO;
import com.kanto_jobs.kanto_jobs.dto.RiderJobDTO;
import com.kanto_jobs.kanto_jobs.dto.RiderSummaryDTO;
import com.kanto_jobs.kanto_jobs.service.RiderJobFeedService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/rider/jobs")
@RequiredArgsConstructor
public class RiderJobController {
    private final RiderJobFeedService feed;

    @GetMapping("/available")
    public List<RiderJobDTO> available(@RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng) { return feed.available(lat, lng); }

    @GetMapping("/active")
    public List<RiderJobDTO> active() { return feed.active(); }

    @GetMapping("/history")
    public Page<RiderHistoryItemDTO> history(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) MerchantOrderStatus status, @RequestParam(required = false) String payment,
            @RequestParam(required = false) String q, @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return feed.history(from, to, status, payment, q, sort, page, size);
    }

    @GetMapping("/summary")
    public RiderSummaryDTO summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                   @RequestParam(required = false) String payment) {
        return feed.summary(from, to, payment);
    }
}
