package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.JobPostRepository;
import com.kanto_jobs.kanto_jobs.repository.TodaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TricycleDispatchServiceTest {
    private final TodaRepository todaRepo = mock(TodaRepository.class);
    private final JobPostRepository jobRepo = mock(JobPostRepository.class);
    private final SystemSettingsService settings = mock(SystemSettingsService.class);
    private final GigCoinLedgerService ledger = mock(GigCoinLedgerService.class);
    private final MerchantOrderService orderService = mock(MerchantOrderService.class);
    private final TricycleDispatchService svc = new TricycleDispatchService(todaRepo, jobRepo, settings, ledger, null, orderService);

    // ~111.2 km per degree of latitude; job pin at (0,0)
    private Toda toda(long id, double km) {
        return Toda.builder().id(id).name("T" + id).lat(km / 111.195).lng(0.0).status(TodaStatus.APPROVED).build();
    }

    private void givenTodas(Toda... t) {
        when(settings.getTricycleMaxRadiusKm()).thenReturn(10.0);
        when(settings.getTricycleDispatchMinutes()).thenReturn(3);
        when(todaRepo.findByStatus(TodaStatus.APPROVED)).thenReturn(List.of(t));
    }

    private JobPost job(DispatchStage stage, Toda current, Set<Long> tried) {
        JobPost j = JobPost.builder().id(9L).status(JobStatus.OPEN).pickupLat(0.0).pickupLng(0.0)
                .poster(User.builder().id(1L).build()).gigPostCost(0).build();
        j.setDispatchStage(stage);
        j.setDispatchToda(current);
        j.setAttemptedTodaIds(new LinkedHashSet<>(tried));
        j.setDispatchExpiresAt(ManilaTime.now().minusMinutes(1));
        when(jobRepo.findByIdForUpdate(9L)).thenReturn(java.util.Optional.of(j));
        return j;
    }

    @Test
    void startPicksNearestToda() {
        givenTodas(toda(3, 12), toda(2, 3), toda(1, 1));
        assertEquals(List.of(1L, 2L), svc.candidates(0, 0).stream().map(Toda::getId).toList());
        JobPost j = JobPost.builder().pickupLat(0.0).pickupLng(0.0).build();
        svc.start(j);
        assertEquals(DispatchStage.SEQUENTIAL, j.getDispatchStage());
        assertEquals(1L, j.getDispatchToda().getId());
        assertTrue(j.getAttemptedTodaIds().contains(1L));
        assertTrue(j.getDispatchExpiresAt().isAfter(ManilaTime.now()));
    }

    @Test
    void startWithNoTodaInRangeConflicts() {
        givenTodas(toda(3, 12));
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> svc.start(JobPost.builder().pickupLat(0.0).pickupLng(0.0).build()));
        assertEquals(409, e.getStatusCode().value());
        assertEquals("No TODA serves this area yet", e.getReason());
    }

    @Test
    void advanceMovesToNextNearestUntried() {
        givenTodas(toda(1, 1), toda(2, 3), toda(3, 5));
        JobPost j = job(DispatchStage.SEQUENTIAL, toda(1, 1), Set.of(1L));
        svc.advance(9L);
        assertEquals(DispatchStage.SEQUENTIAL, j.getDispatchStage());
        assertEquals(2L, j.getDispatchToda().getId());
        assertEquals(Set.of(1L, 2L), j.getAttemptedTodaIds());
        assertTrue(j.getDispatchExpiresAt().isAfter(ManilaTime.now()));
    }

    @Test
    void advanceGoesBroadcastWhenAllTried() {
        givenTodas(toda(1, 1), toda(2, 3));
        JobPost j = job(DispatchStage.SEQUENTIAL, toda(2, 3), Set.of(1L, 2L));
        svc.advance(9L);
        assertEquals(DispatchStage.BROADCAST, j.getDispatchStage());
        assertNull(j.getDispatchToda());
        assertTrue(j.getDispatchExpiresAt().isAfter(ManilaTime.now()));
    }

    @Test
    void advanceBroadcastExpiredCancels() {
        JobPost j = job(DispatchStage.BROADCAST, null, Set.of(1L));
        svc.advance(9L);
        assertEquals(JobStatus.CANCELLED, j.getStatus());
        assertEquals(DispatchStage.EXHAUSTED, j.getDispatchStage());
        assertNull(j.getDispatchExpiresAt());
        verifyNoInteractions(ledger);

        JobPost paid = job(DispatchStage.BROADCAST, null, Set.of(1L));
        paid.setGigPostCost(5);
        svc.advance(9L);
        verify(ledger).creditUser(paid.getPoster(), 5, TransactionType.GIG_CANCEL_REFUND,
                "Tricycle gig #9 found no driver", paid, "system");
    }

    @Test
    void advanceSkipsJobWithApplicants() {
        JobPost j = job(DispatchStage.BROADCAST, null, Set.of(1L));
        j.setApplicantCount(1);
        svc.advance(9L);
        assertEquals(JobStatus.OPEN, j.getStatus());
        assertEquals(DispatchStage.BROADCAST, j.getDispatchStage());
    }

    @Test
    void advanceSkipsLockedJob() {
        JobPost j = job(DispatchStage.LOCKED, toda(1, 1), Set.of(1L));
        svc.advance(9L);
        assertEquals(DispatchStage.LOCKED, j.getDispatchStage());
        assertEquals(JobStatus.OPEN, j.getStatus());
    }

    @Test
    void advanceSkipsNotYetExpired() {
        JobPost j = job(DispatchStage.BROADCAST, null, Set.of(1L));
        j.setDispatchExpiresAt(ManilaTime.now().plusMinutes(5));
        svc.advance(9L);
        assertEquals(JobStatus.OPEN, j.getStatus());
    }

    @Test
    void applyAfterHandoffIsRejected() {
        givenTodas(toda(1, 1), toda(2, 3));
        JobPost j = job(DispatchStage.SEQUENTIAL, toda(1, 1), Set.of(1L));
        TricycleAccessService access = new TricycleAccessService(null);
        assertTrue(access.isOfferedTo(j, 1L));
        svc.advance(9L);
        assertFalse(access.isOfferedTo(j, 1L));
        assertTrue(access.isOfferedTo(j, 2L));
    }

    @Test
    void advanceSkipsTodaApprovedAfterStart() {
        Toda late = toda(2, 3);
        late.setReviewedAt(ManilaTime.now());
        givenTodas(toda(1, 1), late);
        JobPost j = job(DispatchStage.SEQUENTIAL, toda(1, 1), Set.of(1L));
        j.setCreatedAt(ManilaTime.now().minusMinutes(10));
        svc.advance(9L);
        assertEquals(DispatchStage.BROADCAST, j.getDispatchStage());
        assertNull(j.getDispatchToda());
    }

    @Test
    void exhaustedOrderGigCallsOnDispatchExhausted() {
        givenTodas(toda(1, 1));
        JobPost j = job(DispatchStage.BROADCAST, null, Set.of(1L));
        j.setMerchantOrderId(50L);
        svc.advance(9L);
        assertEquals(DispatchStage.EXHAUSTED, j.getDispatchStage());
        verify(orderService).onDispatchExhausted(j);
    }
}
