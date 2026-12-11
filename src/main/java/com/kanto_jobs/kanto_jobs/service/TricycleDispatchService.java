package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.JobPostRepository;
import com.kanto_jobs.kanto_jobs.repository.TodaRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@Slf4j
public class TricycleDispatchService {
    private final TodaRepository todaRepo;
    private final JobPostRepository jobRepo;
    private final SystemSettingsService settings;
    private final GigCoinLedgerService gigCoinLedgerService;
    /** Self proxy so sweep() reaches advance() through @Transactional (own tx + row lock per job). */
    private final TricycleDispatchService self;
    private final MerchantOrderService merchantOrderService;

    public TricycleDispatchService(TodaRepository todaRepo, JobPostRepository jobRepo, SystemSettingsService settings,
                                   GigCoinLedgerService gigCoinLedgerService, @Lazy TricycleDispatchService self,
                                   @Lazy MerchantOrderService merchantOrderService) {
        this.todaRepo = todaRepo;
        this.jobRepo = jobRepo;
        this.settings = settings;
        this.gigCoinLedgerService = gigCoinLedgerService;
        this.self = self;
        this.merchantOrderService = merchantOrderService;
    }

    public List<Toda> candidates(double lat, double lng) {
        double max = settings.getTricycleMaxRadiusKm();
        return todaRepo.findByStatus(TodaStatus.APPROVED).stream()
                .filter(t -> dist(t, lat, lng) <= max)
                .sorted(Comparator.comparingDouble(t -> dist(t, lat, lng)))
                .toList();
    }

    public boolean hasCoverage(double lat, double lng) {
        return !candidates(lat, lng).isEmpty();
    }

    private static double dist(Toda t, double lat, double lng) {
        return GeoUtil.haversineKm(lat, lng, t.getLat(), t.getLng());
    }

    public void start(JobPost job) {
        List<Toda> list = candidates(job.getPickupLat(), job.getPickupLng());
        if (list.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT, "No TODA serves this area yet");
        Toda nearest = list.get(0);
        job.setDispatchStage(DispatchStage.SEQUENTIAL);
        job.setDispatchToda(nearest);
        job.setDispatchExpiresAt(newExpiry());
        job.getAttemptedTodaIds().add(nearest.getId());
    }

    public void lockOnFirstApply(JobPost job, Toda driverToda) {
        job.setDispatchStage(DispatchStage.LOCKED);
        job.setDispatchToda(driverToda);
        job.setDispatchExpiresAt(null);
    }

    @Scheduled(fixedDelay = 15000)
    public void sweep() {
        for (Long id : jobRepo.findDueForDispatch(ManilaTime.now())) {
            try {
                self.advance(id);
            } catch (Exception e) {
                log.error("Tricycle dispatch advance failed for job {}", id, e);
            }
        }
    }

    @Transactional
    public void advance(Long jobId) {
        JobPost job = jobRepo.findByIdForUpdate(jobId).orElse(null);
        if (job == null || job.getStatus() != JobStatus.OPEN) return;
        DispatchStage stage = job.getDispatchStage();
        if (stage != DispatchStage.SEQUENTIAL && stage != DispatchStage.BROADCAST) return;
        if (job.getDispatchExpiresAt() == null || !job.getDispatchExpiresAt().isBefore(ManilaTime.now())) return;
        if (job.getApplicantCount() != null && job.getApplicantCount() > 0) return;

        if (stage == DispatchStage.SEQUENTIAL) {
            Toda next = candidates(job.getPickupLat(), job.getPickupLng()).stream()
                    .filter(t -> !job.getAttemptedTodaIds().contains(t.getId()))
                    // TODAs approved after the gig started are not added mid-dispatch
                    .filter(t -> t.getReviewedAt() == null || job.getCreatedAt() == null || !t.getReviewedAt().isAfter(job.getCreatedAt()))
                    .findFirst().orElse(null);
            if (next != null) {
                job.setDispatchToda(next);
                job.getAttemptedTodaIds().add(next.getId());
            } else {
                job.setDispatchStage(DispatchStage.BROADCAST);
                job.setDispatchToda(null);
            }
            job.setDispatchExpiresAt(newExpiry());
        } else {
            job.setStatus(JobStatus.CANCELLED);
            job.setDispatchStage(DispatchStage.EXHAUSTED);
            job.setDispatchExpiresAt(null);
            job.setUpdatedAt(ManilaTime.now());
            int cost = job.getGigPostCost() == null ? 0 : job.getGigPostCost();
            if (cost > 0) {
                gigCoinLedgerService.creditUser(job.getPoster(), cost, TransactionType.GIG_CANCEL_REFUND,
                        "Tricycle gig #" + job.getId() + " found no driver", job, "system");
            }
        }
        jobRepo.save(job);
        if (job.getStatus() == JobStatus.CANCELLED) merchantOrderService.onDispatchExhausted(job);
    }

    private LocalDateTime newExpiry() {
        return ManilaTime.now().plusMinutes(settings.getTricycleDispatchMinutes());
    }
}
