package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.dto.RiderJobDTO;
import com.kanto_jobs.kanto_jobs.service.RiderJobFeedService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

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
}
