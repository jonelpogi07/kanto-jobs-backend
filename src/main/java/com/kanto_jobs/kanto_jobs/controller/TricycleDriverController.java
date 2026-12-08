package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.dto.TricycleDriverDTO;
import com.kanto_jobs.kanto_jobs.dto.TricycleDriverRequest;
import com.kanto_jobs.kanto_jobs.repository.TricycleDriverRepository;
import com.kanto_jobs.kanto_jobs.service.TricycleApprovalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/tricycle-drivers")
@RequiredArgsConstructor
public class TricycleDriverController {
    private final CurrentUser currentUser;
    private final TricycleApprovalService approvals;
    private final TricycleDriverRepository drivers;

    @PostMapping
    public TricycleDriverDTO apply(@Valid @RequestBody TricycleDriverRequest req) {
        return TricycleDriverDTO.from(approvals.applyAsDriver(currentUser.requireNonAdmin(), req));
    }

    @GetMapping("/me")
    public TricycleDriverDTO mine() {
        return drivers.findByUserId(currentUser.requireNonAdmin().getId()).map(TricycleDriverDTO::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No driver profile found"));
    }

    @PutMapping("/me")
    public TricycleDriverDTO resubmit(@Valid @RequestBody TricycleDriverRequest req) {
        return TricycleDriverDTO.from(approvals.resubmitDriver(currentUser.requireNonAdmin(), req));
    }
}
