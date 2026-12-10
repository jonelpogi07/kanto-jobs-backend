package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.DriverReviewRequest;
import com.kanto_jobs.kanto_jobs.dto.RegisterTodaRequest;
import com.kanto_jobs.kanto_jobs.dto.TricycleDriverRequest;
import com.kanto_jobs.kanto_jobs.repository.TodaRepository;
import com.kanto_jobs.kanto_jobs.repository.TricycleDriverRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TricycleApprovalServiceTest {
    private static String prevCloud;
    @BeforeAll static void cloud() {
        prevCloud = com.kanto_jobs.kanto_jobs.common.UploadUrl.configuredCloudName();
        com.kanto_jobs.kanto_jobs.common.UploadUrl.configure("cloudinary://k:s@c");
    }
    @org.junit.jupiter.api.AfterAll static void restoreCloud() {
        com.kanto_jobs.kanto_jobs.common.UploadUrl.configure("cloudinary://k:s@" + prevCloud);
    }

    private final TodaRepository todas = mock(TodaRepository.class);
    private final TricycleDriverRepository drivers = mock(TricycleDriverRepository.class);
    private final TricycleApprovalService svc = new TricycleApprovalService(todas, drivers);

    private final User president = User.builder().id(1L).build();
    private final User driverUser = User.builder().id(2L).build();

    TricycleApprovalServiceTest() {
        when(todas.save(any())).thenAnswer(i -> i.getArgument(0));
        when(todas.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        when(drivers.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private RegisterTodaRequest todaReq() {
        RegisterTodaRequest r = new RegisterTodaRequest();
        r.setName("Sample TODA"); r.setBarangay("Brgy 1"); r.setCity("Manila");
        r.setLat(14.6); r.setLng(121.0);
        r.setLtfrbPermitNumber("P-1"); r.setLtfrbPermitUrl("https://res.cloudinary.com/c/p.jpg");
        r.setLicenseNumber("N01-23-456789"); r.setLicenseUrl("https://res.cloudinary.com/c/l.jpg");
        r.setPlateNumber("ab 1234"); r.setBodyNumber("12");
        return r;
    }

    private TricycleDriverRequest driverReq(Long todaId) {
        TricycleDriverRequest r = new TricycleDriverRequest();
        r.setTodaId(todaId); r.setLicenseNumber("N01-23-456789"); r.setLicenseUrl("https://res.cloudinary.com/c/l.jpg");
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
    void nonUploadLinksAreRefused() {
        TricycleDriverRequest d = driverReq(5L); d.setLicenseUrl("javascript:alert(1)");
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.applyAsDriver(driverUser, d));
        RegisterTodaRequest t = todaReq(); t.setLtfrbPermitUrl("http://evil.example/p.jpg");
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.registerToda(president, t));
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
    void registerDuplicateNameInCityConflicts() {
        when(todas.existsByNameIgnoreCaseAndCityIgnoreCaseAndIdNot("Sample TODA", "Manila", -1L)).thenReturn(true);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> svc.registerToda(president, todaReq()));
        assertEquals(409, e.getStatusCode().value());
        assertEquals("A TODA with this name already exists in Manila", e.getReason());
    }

    @Test
    void registerUniqueIndexRaceMapsTo409() {
        when(todas.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("violates unique constraint \"uk_toda_name_city\""));
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> svc.registerToda(president, todaReq()));
        assertEquals("A TODA with this name already exists in Manila", e.getReason());
    }

    @Test
    void resubmitUnderOwnNameIsAllowed() {
        Toda t = toda(9L, TodaStatus.REJECTED);
        TricycleDriver pd = driver(10L, president, t, TricycleDriverStatus.REJECTED);
        when(todas.findByPresidentId(1L)).thenReturn(Optional.of(t));
        when(drivers.findByUserId(1L)).thenReturn(Optional.of(pd));
        assertEquals(TodaStatus.PENDING, svc.resubmitToda(president, todaReq()).getStatus());
        verify(todas).existsByNameIgnoreCaseAndCityIgnoreCaseAndIdNot("Sample TODA", "Manila", 9L);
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

    private com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest mod(com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action a, String reason) {
        var r = new com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest();
        r.setAction(a); r.setReason(reason);
        return r;
    }

    private static final com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action APPROVE = com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action.APPROVE;
    private static final com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action REJECT = com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action.REJECT;
    private static final com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action SUSPEND = com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action.SUSPEND;
    private static final com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action REINSTATE = com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action.REINSTATE;

    @Test
    void adminApproveTodaApprovesPresidentDriver() {
        Toda t = toda(5L, TodaStatus.PENDING);
        TricycleDriver pd = driver(8L, president, t, TricycleDriverStatus.PENDING_ADMIN);
        when(todas.findById(5L)).thenReturn(Optional.of(t));
        when(drivers.findByUserId(1L)).thenReturn(Optional.of(pd));
        svc.adminModerateToda(5L, mod(APPROVE, null), "admin@x.com");
        assertEquals(TodaStatus.APPROVED, t.getStatus());
        assertEquals("admin@x.com", t.getReviewedBy());
        assertNotNull(t.getReviewedAt());
        assertEquals(TricycleDriverStatus.APPROVED, pd.getStatus());
    }

    @Test
    void adminRejectTodaRejectsPresidentDriver() {
        Toda t = toda(5L, TodaStatus.PENDING);
        TricycleDriver pd = driver(8L, president, t, TricycleDriverStatus.PENDING_ADMIN);
        when(todas.findById(5L)).thenReturn(Optional.of(t));
        when(drivers.findByUserId(1L)).thenReturn(Optional.of(pd));
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.adminModerateToda(5L, mod(REJECT, " "), "a"));
        svc.adminModerateToda(5L, mod(REJECT, "bad permit"), "a");
        assertEquals(TodaStatus.REJECTED, t.getStatus());
        assertEquals("bad permit", t.getRejectionReason());
        assertEquals(TricycleDriverStatus.REJECTED, pd.getStatus());
        assertEquals(RejectedBy.ADMIN, pd.getRejectedBy());
    }

    @Test
    void adminTodaIllegalTransitionConflicts() {
        Toda t = toda(5L, TodaStatus.APPROVED);
        when(todas.findById(5L)).thenReturn(Optional.of(t));
        assertStatus(HttpStatus.CONFLICT, () -> svc.adminModerateToda(5L, mod(APPROVE, null), "a"));
        assertStatus(HttpStatus.NOT_FOUND, () -> svc.adminModerateToda(99L, mod(APPROVE, null), "a"));
    }

    @Test
    void adminCannotApproveDriverStillPendingToda() {
        TricycleDriver d = driver(8L, driverUser, toda(5L, TodaStatus.APPROVED), TricycleDriverStatus.PENDING_TODA);
        when(drivers.findById(8L)).thenReturn(Optional.of(d));
        assertStatus(HttpStatus.CONFLICT, () -> svc.adminModerateDriver(8L, mod(APPROVE, null), "a"));
    }

    @Test
    void adminRejectsDriverAtEitherPendingStage() {
        for (TricycleDriverStatus s : new TricycleDriverStatus[]{TricycleDriverStatus.PENDING_TODA, TricycleDriverStatus.PENDING_ADMIN}) {
            TricycleDriver d = driver(8L, driverUser, toda(5L, TodaStatus.APPROVED), s);
            when(drivers.findById(8L)).thenReturn(Optional.of(d));
            svc.adminModerateDriver(8L, mod(REJECT, "no"), "a");
            assertEquals(TricycleDriverStatus.REJECTED, d.getStatus());
            assertEquals(RejectedBy.ADMIN, d.getRejectedBy());
            assertEquals("a", d.getAdminReviewedBy());
        }
    }

    @Test
    void adminSuspendAndReinstateDriver() {
        TricycleDriver d = driver(8L, driverUser, toda(5L, TodaStatus.APPROVED), TricycleDriverStatus.APPROVED);
        when(drivers.findById(8L)).thenReturn(Optional.of(d));
        assertStatus(HttpStatus.BAD_REQUEST, () -> svc.adminModerateDriver(8L, mod(SUSPEND, null), "a"));
        svc.adminModerateDriver(8L, mod(SUSPEND, "complaints"), "a");
        assertEquals(TricycleDriverStatus.SUSPENDED, d.getStatus());
        svc.adminModerateDriver(8L, mod(REINSTATE, null), "a");
        assertEquals(TricycleDriverStatus.APPROVED, d.getStatus());
        assertNull(d.getRejectionReason());
    }
}
