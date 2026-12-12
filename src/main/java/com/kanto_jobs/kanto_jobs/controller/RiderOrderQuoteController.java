package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.dto.CodStatusDTO;
import com.kanto_jobs.kanto_jobs.dto.DeliveryQuoteDTO;
import com.kanto_jobs.kanto_jobs.service.CodPolicy;
import com.kanto_jobs.kanto_jobs.service.DeliveryFeeCalculator;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/rider-orders")
@RequiredArgsConstructor
public class RiderOrderQuoteController {
    private final DeliveryFeeCalculator calculator;
    private final CodPolicy codPolicy;
    private final CurrentUser currentUser;

    @GetMapping("/quote")
    public DeliveryQuoteDTO quote(@RequestParam double fromLat, @RequestParam double fromLng,
                                  @RequestParam double toLat, @RequestParam double toLng) {
        GeoUtil.requireValidPin(fromLat, fromLng, true);
        GeoUtil.requireValidPin(toLat, toLng, true);
        return calculator.quote(fromLat, fromLng, toLat, toLng);
    }

    @GetMapping("/cod-status")
    public CodStatusDTO codStatus(@RequestParam(defaultValue = "0") double total) {
        return codPolicy.status(currentUser.requireNonAdmin(), total);
    }
}
