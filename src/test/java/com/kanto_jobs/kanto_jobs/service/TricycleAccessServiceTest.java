package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.TricycleDriverRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TricycleAccessServiceTest {
    private final TricycleDriverRepository drivers = mock(TricycleDriverRepository.class);
    private final TricycleAccessService svc = new TricycleAccessService(drivers);

    private Optional<TricycleDriver> driver(TricycleDriverStatus ds, TodaStatus ts) {
        Toda toda = Toda.builder().id(1L).status(ts).build();
        return Optional.of(TricycleDriver.builder().id(2L).toda(toda).status(ds).build());
    }

    @Test
    void suspendedTodaDriverIsNotActive() {
        when(drivers.findByUserId(5L)).thenReturn(driver(TricycleDriverStatus.APPROVED, TodaStatus.SUSPENDED));
        assertTrue(svc.activeDriver(User.builder().id(5L).build()).isEmpty());
    }

    @Test
    void approvedDriverInApprovedTodaIsActive() {
        when(drivers.findByUserId(5L)).thenReturn(driver(TricycleDriverStatus.APPROVED, TodaStatus.APPROVED));
        assertTrue(svc.activeDriver(User.builder().id(5L).build()).isPresent());
    }

    @Test
    void isOfferedToFollowsStage() {
        Toda t = Toda.builder().id(1L).build();
        JobPost job = new JobPost();
        job.setDispatchToda(t);
        job.setAttemptedTodaIds(Set.of(7L));
        job.setDispatchStage(DispatchStage.SEQUENTIAL);
        assertTrue(svc.isOfferedTo(job, 1L));
        assertFalse(svc.isOfferedTo(job, 7L));
        job.setDispatchStage(DispatchStage.LOCKED);
        assertTrue(svc.isOfferedTo(job, 1L));
        job.setDispatchStage(DispatchStage.BROADCAST);
        assertTrue(svc.isOfferedTo(job, 7L));
        assertFalse(svc.isOfferedTo(job, 1L));
        job.setDispatchStage(DispatchStage.EXHAUSTED);
        assertFalse(svc.isOfferedTo(job, 7L));
        job.setDispatchStage(null);
        assertFalse(svc.isOfferedTo(job, 1L));
    }
}
