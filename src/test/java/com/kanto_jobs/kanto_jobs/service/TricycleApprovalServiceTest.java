package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.DriverReviewRequest;
import com.kanto_jobs.kanto_jobs.dto.RegisterTodaRequest;
import com.kanto_jobs.kanto_jobs.dto.TricycleDriverRequest;
import com.kanto_jobs.kanto_jobs.repository.TodaRepository;
import com.kanto_jobs.kanto_jobs.repository.TricycleDriverRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TricycleApprovalServiceTest {
    private final TodaRepository todas = mock(TodaRepository.class);
    private final TricycleDriverRepository drivers = mock(TricycleDriverRepository.class);
    private final TricycleApprovalService svc = new TricycleApprovalService(todas, drivers);

    private final User president = User.builder().id(1L).build();
    private final User driverUser = User.builder().id(2L).build();

    TricycleApprovalServiceTest() {
        when(todas.save(any())).thenAnswer(i -> i.getArgument(0));
        when(drivers.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private RegisterTodaRequest todaReq() {
        RegisterTodaRequest r = new RegisterTodaRequest();
        r.setName("Sample TODA"); r.setBarangay("Brgy 1"); r.setCity("Manila");
        r.setLat(14.6); r.setLng(121.0);
        r.setLtfrbPermitNumber("P-1"); r.setLtfrbPermitUrl("http://x/p");
        r.setLicenseNumber("N01-23-456789"); r.setLicenseUrl("http://x/l");
        r.setPlateNumber("ab 1234"); r.setBodyNumber("12");
        return r;
    }

    private TricycleDriverRequest driverReq(Long todaId) {
        TricycleDriverRequest r = new TricycleDriverRequest();
        r.setTodaId(todaId); r.setLicenseNumber("N01-23-456789"); r.setLicenseUrl("http://x/l");
        r.setPlateNumber("CD5678"); r.setBodyNumber("7");
        return r;
    }

    private Toda toda(Long id, TodaStatus s) {
        return Toda.builder().id(id).president(president).status(s).build();
    }

    private TricycleDriver driver(Long id, User u, Toda t, TricycleDriverStatus s) {
        return TricycleDriver.builder().id(id).user(u).toda(t).status(s).build();
    }

    private DriverReviewRequest review(DriverReviewRequest.Action a, String reason) {
        DriverReviewRequest r = new DriverReviewRequest();
        r.setAction(a); r.setReason(reason);
        return r;
    }

    private void assertStatus(HttpStatus expected, Runnable r) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, r::run);
        assertEquals(expected, HttpStatus.valueOf(e.getStatusCode().value()));
    }

    @Test
    void registerTodaCreatesPendingTodaAndPresidentDriver() {
        Toda t = svc.registerToda(president, todaReq());
        assertEquals(TodaStatus.PENDING, t.getStatus());
        var cap = org.mockito.ArgumentCaptor.forClass(TricycleDriver.class);
        verify(drivers).save(cap.capture());
        assertEquals(TricycleDriverStatus.PENDING_ADMIN, cap.getValue().getStatus());
        assertEquals("AB1234", cap.getValue().getPlateNumber());
    }

    @Test
    void registerTodaTwiceConflicts() {
        when(todas.findByPresidentId(1L)).thenReturn(Optional.of(toda(9L, TodaStatus.PENDING)));
        assertStatus(HttpStatus.CONFLICT, () -> svc.registerToda(president, todaReq()));
    }

    @Test
    void driverMustPickApprovedToda() {
        when(todas.findById(5L)).thenReturn(Optional.of(toda(5L, TodaStatus.PENDING)));
        assertStatus(HttpStatus.CONFLICT, () -> svc.applyAsDriver(driverUser, driverReq(5L)));
    }

    @Test
    void presidentApproveMovesToPendingAdmin() {
        Toda t = toda(5L, TodaStatus.APPROVED);
        when(todas.findByPresidentId(1L)).thenReturn(Optional.of(t));
        when(drivers.findById(10L)).thenReturn(Optional.of(driver(10L, driverUser, t, TricycleDriverStatus.PENDING_TODA)));
        assertEquals(TricycleDriverStatus.PENDING_ADMIN,
                svc.presidentReview(president, 10L, review(DriverReviewRequest.Action.APPROVE, null)).getStatus());
    }

    @Test
    void presidentRejectSetsRejectedByToda() {
        Toda t = toda(5L, TodaStatus.APPROVED);
        when(todas.findByPresidentId(1L)).thenReturn(Optional.of(t));
        when(drivers.findById(10L)).thenReturn(Optional.of(driver(10L, driverUser, t, TricycleDriverStatus.PENDING_TODA)));
        TricycleDriver d = svc.presidentReview(president, 10L, review(DriverReviewRequest.Action.REJECT, "bad"));
        assertEquals(TricycleDriverStatus.REJECTED, d.getStatus());
        assertEquals(RejectedBy.TODA, d.getRejectedBy());
        assertEquals("bad", d.getRejectionReason());
    }

    @Test
    void presidentCannotReviewOtherTodasDriver() {
        when(todas.findByPresidentId(1L)).thenReturn(Optional.of(toda(5L, TodaStatus.APPROVED)));
        when(drivers.findById(10L)).thenReturn(Optional.of(
                driver(10L, driverUser, toda(6L, TodaStatus.APPROVED), TricycleDriverStatus.PENDING_TODA)));
        assertStatus(HttpStatus.FORBIDDEN,
                () -> svc.presidentReview(president, 10L, review(DriverReviewRequest.Action.APPROVE, null)));
    }

    @Test
    void presidentCannotApprovePendingAdmin() {
        Toda t = toda(5L, TodaStatus.APPROVED);
        when(todas.findByPresidentId(1L)).thenReturn(Optional.of(t));
        when(drivers.findById(10L)).thenReturn(Optional.of(driver(10L, driverUser, t, TricycleDriverStatus.PENDING_ADMIN)));
        assertStatus(HttpStatus.CONFLICT,
                () -> svc.presidentReview(president, 10L, review(DriverReviewRequest.Action.APPROVE, null)));
    }

    @Test
    void presidentCannotSuspendSelf() {
        Toda t = toda(5L, TodaStatus.APPROVED);
        when(todas.findByPresidentId(1L)).thenReturn(Optional.of(t));
        when(drivers.findById(10L)).thenReturn(Optional.of(driver(10L, president, t, TricycleDriverStatus.APPROVED)));
        assertStatus(HttpStatus.CONFLICT,
                () -> svc.presidentReview(president, 10L, review(DriverReviewRequest.Action.SUSPEND, "x")));
    }

    @Test
    void rejectedDriverResubmitReturnsToPendingToda() {
        Toda t = toda(5L, TodaStatus.APPROVED);
        TricycleDriver d = driver(10L, driverUser, t, TricycleDriverStatus.REJECTED);
        d.setRejectedBy(RejectedBy.TODA); d.setRejectionReason("bad");
        when(drivers.findByUserId(2L)).thenReturn(Optional.of(d));
        when(todas.findById(5L)).thenReturn(Optional.of(t));
        TricycleDriver r = svc.resubmitDriver(driverUser, driverReq(5L));
        assertEquals(TricycleDriverStatus.PENDING_TODA, r.getStatus());
        assertNull(r.getRejectionReason());
        assertNull(r.getRejectedBy());
    }

    @Test
    void duplicateBodyNumberInSameTodaConflicts() {
        when(todas.findById(5L)).thenReturn(Optional.of(toda(5L, TodaStatus.APPROVED)));
        when(drivers.existsByTodaIdAndBodyNumberAndStatusNotAndIdNot(eq(5L), eq("7"), any(), anyLong())).thenReturn(true);
        assertStatus(HttpStatus.CONFLICT, () -> svc.applyAsDriver(driverUser, driverReq(5L)));
    }

    @Test
    void sameBodyNumberInOtherTodaAllowed() {
        when(todas.findById(6L)).thenReturn(Optional.of(toda(6L, TodaStatus.APPROVED)));
        when(drivers.existsByTodaIdAndBodyNumberAndStatusNotAndIdNot(eq(5L), eq("7"), any(), anyLong())).thenReturn(true);
        assertEquals(TricycleDriverStatus.PENDING_TODA, svc.applyAsDriver(driverUser, driverReq(6L)).getStatus());
    }
}
