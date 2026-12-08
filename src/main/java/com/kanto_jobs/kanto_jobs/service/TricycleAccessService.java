package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.TricycleDriverRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TricycleAccessService {
    private final TricycleDriverRepository drivers;

    public Optional<TricycleDriver> activeDriver(User u) {
        return drivers.findByUserId(u.getId()).filter(d ->
                d.getStatus() == TricycleDriverStatus.APPROVED && d.getToda().getStatus() == TodaStatus.APPROVED);
    }

    public boolean isOfferedTo(JobPost job, Long todaId) {
        if (job.getDispatchStage() == null) return false;
        return switch (job.getDispatchStage()) {
            case SEQUENTIAL, LOCKED -> job.getDispatchToda() != null && job.getDispatchToda().getId().equals(todaId);
            case BROADCAST -> job.getAttemptedTodaIds().contains(todaId);
            default -> false;
        };
    }
}
