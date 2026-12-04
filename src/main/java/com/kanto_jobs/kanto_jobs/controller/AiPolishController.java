package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.dto.PolishGigRequest;
import com.kanto_jobs.kanto_jobs.dto.PolishGigResponse;
import com.kanto_jobs.kanto_jobs.service.AiPolishService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class AiPolishController {
    private final AiPolishService aiPolishService;

    @PostMapping("/polish-gig")
    public PolishGigResponse polishGig(@Valid @RequestBody PolishGigRequest request) {
        return aiPolishService.polishGig(request);
    }
}
