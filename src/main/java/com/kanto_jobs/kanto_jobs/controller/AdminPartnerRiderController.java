package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.domain.PartnerRiderStatus;
import com.kanto_jobs.kanto_jobs.dto.PartnerRiderDTO;
import com.kanto_jobs.kanto_jobs.dto.RiderModerationRequest;
import com.kanto_jobs.kanto_jobs.service.AdminAuditService;
import com.kanto_jobs.kanto_jobs.service.PartnerRiderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/partner-riders")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminPartnerRiderController {
    private final PartnerRiderService riders;
    private final AdminAuditService audit;

    @GetMapping
    public Page<PartnerRiderDTO> list(@RequestParam(required = false) PartnerRiderStatus status,
                                      @RequestParam(defaultValue = "0") int page) {
        return riders.list(status, page);
    }

    @PostMapping("/{id}/moderate")
    public PartnerRiderDTO moderate(@PathVariable Long id, @Valid @RequestBody RiderModerationRequest req) {
        PartnerRiderDTO d = riders.moderate(id, req);
        audit.record("MODERATE_PARTNER_RIDER", "PARTNER_RIDER", id, "action=" + req.getAction());
        return d;
    }
}
