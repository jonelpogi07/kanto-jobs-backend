package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.repository.TodaRepository;
import com.kanto_jobs.kanto_jobs.repository.TricycleDriverRepository;
import com.kanto_jobs.kanto_jobs.service.TricycleApprovalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/todas")
@RequiredArgsConstructor
public class TodaController {
    private final CurrentUser currentUser;
    private final TricycleApprovalService approvals;
    private final TodaRepository todas;
    private final TricycleDriverRepository drivers;

    private TodaDTO dto(Toda t, User president) {
        return TodaDTO.from(t, drivers.findByUserId(president.getId()).orElse(null));
    }

    @PostMapping
    public TodaDTO register(@Valid @RequestBody RegisterTodaRequest req) {
        User u = currentUser.requireNonAdmin();
        return dto(approvals.registerToda(u, req), u);
    }

    @GetMapping("/me")
    public TodaDTO mine() {
        User u = currentUser.requireNonAdmin();
        Toda t = todas.findByPresidentId(u.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No TODA found"));
        return dto(t, u);
    }

    @PutMapping("/me")
    public TodaDTO resubmit(@Valid @RequestBody RegisterTodaRequest req) {
        User u = currentUser.requireNonAdmin();
        return dto(approvals.resubmitToda(u, req), u);
    }

    @GetMapping
    public List<TodaOptionDTO> options(@RequestParam(required = false) String q) {
        currentUser.requireNonAdmin();
        String needle = q == null ? "" : q.trim().toLowerCase();
        return todas.findByStatus(TodaStatus.APPROVED).stream()
                .filter(t -> needle.isEmpty() || (t.getName() + " " + t.getBarangay() + " " + t.getCity()).toLowerCase().contains(needle))
                .map(TodaOptionDTO::from).toList();
    }

    @GetMapping("/me/drivers")
    public Page<TricycleDriverDTO> myDrivers(@RequestParam(required = false) TricycleDriverStatus status,
                                             @RequestParam(defaultValue = "0") int page) {
        User u = currentUser.requireNonAdmin();
        Toda t = todas.findByPresidentId(u.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No TODA found"));
        PageRequest pr = PageRequest.of(Math.max(page, 0), 20, Sort.by(Sort.Order.desc("createdAt")));
        return (status == null ? drivers.findByTodaId(t.getId(), pr) : drivers.findByTodaIdAndStatus(t.getId(), status, pr))
                .map(TricycleDriverDTO::from);
    }

    @PostMapping("/me/drivers/{id}/review")
    public TricycleDriverDTO review(@PathVariable Long id, @Valid @RequestBody DriverReviewRequest req) {
        return TricycleDriverDTO.from(approvals.presidentReview(currentUser.requireNonAdmin(), id, req));
    }
}
