package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.CreateTricycleGigRequest;
import com.kanto_jobs.kanto_jobs.dto.JobPostDTO;
import com.kanto_jobs.kanto_jobs.dto.PinDTO;
import com.kanto_jobs.kanto_jobs.repository.JobPostRepository;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;
import com.kanto_jobs.kanto_jobs.service.TricycleAccessService;
import com.kanto_jobs.kanto_jobs.service.TricycleDispatchService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class TricycleControllerTest {
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final SystemSettingsService settings = mock(SystemSettingsService.class);
    private final TricycleAccessService access = mock(TricycleAccessService.class);
    private final JobPostRepository jobRepo = mock(JobPostRepository.class);
    private final UserRepository userRepo = mock(UserRepository.class);
    private final JobController jobController = mock(JobController.class);
    private final TricycleDispatchService dispatch = mock(TricycleDispatchService.class);
    private final TricycleController controller =
        new TricycleController(currentUser, settings, dispatch, access, jobRepo, userRepo, jobController);
    private final User user = User.builder().id(5L).build();

    TricycleControllerTest() {
        when(currentUser.requireNonAdmin()).thenReturn(user);
        when(settings.isTricycleEnabled()).thenReturn(true);
        when(settings.getMinGigRate()).thenReturn(20);
        when(jobController.toDto(any(), any())).thenReturn(new JobPostDTO());
    }

    private static CreateTricycleGigRequest request(TricycleMode mode) { return request(mode.name()); }

    private static CreateTricycleGigRequest request(String mode) {
        CreateTricycleGigRequest r = new CreateTricycleGigRequest();
        r.setMode(mode);
        r.setDescription("Ride to the market");
        r.setPickup(new PinDTO(15.49, 120.59, "Plaza", "San Nicolas", "Bamban"));
        r.setDropoff(new PinDTO(15.50, 120.60, "Market", "Banaba", "Bamban"));
        r.setAmount(50.0);
        return r;
    }

    @Test
    void createPasakayStartsDispatch() {
        doAnswer(i -> {
            JobPost j = i.getArgument(0);
            j.setDispatchStage(DispatchStage.SEQUENTIAL);
            return null;
        }).when(dispatch).start(any());

        controller.create(request(TricycleMode.PASAKAY));

        ArgumentCaptor<JobPost> saved = ArgumentCaptor.forClass(JobPost.class);
        verify(jobRepo).save(saved.capture());
        JobPost job = saved.getValue();
        assertEquals(DispatchStage.SEQUENTIAL, job.getDispatchStage());
        assertEquals(JobCategory.ERRANDS_DELIVERY, job.getCategory());
        assertEquals(TricycleMode.PASAKAY, job.getTricycleMode());
        assertEquals("Pasakay: Brgy. San Nicolas → Brgy. Banaba", job.getTitle());
        assertEquals("San Nicolas", job.getPickupBarangay());
        assertEquals("Banaba", job.getDropoffBarangay());
        assertEquals("San Nicolas", job.getBarangay());
        assertEquals("Bamban", job.getCity());
        assertEquals(0, job.getGigPostCost());
    }

    @Test
    void scheduledAtIsRefused() {
        CreateTricycleGigRequest r = request(TricycleMode.PASAKAY);
        r.setScheduledAt(com.kanto_jobs.kanto_jobs.common.ManilaTime.now().plusDays(1));
        assertStatus(400, () -> controller.create(r));
        verify(jobRepo, never()).save(any());
    }

    @Test
    void pasakayWithoutTimingIsSavedImmediate() {
        controller.create(request(TricycleMode.PASAKAY));
        ArgumentCaptor<JobPost> saved = ArgumentCaptor.forClass(JobPost.class);
        verify(jobRepo).save(saved.capture());
        assertEquals(JobTiming.URGENT, saved.getValue().getTiming());
        assertNull(saved.getValue().getScheduledAt());
    }

    @Test
    void pasakayIgnoresSuppliedTimingAndKeepsImmediate() {
        CreateTricycleGigRequest r = request(TricycleMode.PASAKAY);
        r.setTiming(JobTiming.SCHEDULED);
        controller.create(r);
        ArgumentCaptor<JobPost> saved = ArgumentCaptor.forClass(JobPost.class);
        verify(jobRepo).save(saved.capture());
        assertEquals(JobTiming.URGENT, saved.getValue().getTiming());
    }

    @Test
    void paymentMethodsOtherThanCashOrGcashAreRefused() {
        CreateTricycleGigRequest r = request(TricycleMode.PASAKAY);
        r.setPaymentMethods(List.of(PaymentMethod.MAYA));
        assertStatus(400, () -> controller.create(r));
        CreateTricycleGigRequest ok = request(TricycleMode.PASAKAY);
        ok.setPaymentMethods(List.of(PaymentMethod.CASH, PaymentMethod.GCASH));
        controller.create(ok);
        verify(jobRepo).save(any());
    }

    @Test
    void fromMerchantEndpointIsGone() {
        assertTrue(java.util.Arrays.stream(JobController.class.getDeclaredMethods())
            .noneMatch(m -> m.getName().equals("createFromMerchant")));
    }

    private void assertStatus(int status, org.junit.jupiter.api.function.Executable e) {
        assertEquals(status, assertThrows(ResponseStatusException.class, e).getStatusCode().value());
    }

    @Test
    void createTitleIgnoresLabelsAndUsesBarangays() {
        CreateTricycleGigRequest r = request(TricycleMode.PASAKAY);
        r.setPickup(new PinDTO(15.49, 120.59, "Plaza", "San Nicolas", "Bamban"));
        r.setDropoff(new PinDTO(15.50, 120.60, "Market", "Banaba", "Bamban"));

        controller.create(r);

        ArgumentCaptor<JobPost> saved = ArgumentCaptor.forClass(JobPost.class);
        verify(jobRepo).save(saved.capture());
        assertEquals("Pasakay: Brgy. San Nicolas → Brgy. Banaba", saved.getValue().getTitle());
    }

    @Test
    void createRejectsMissingPinBarangayOrCity() {
        CreateTricycleGigRequest a = request(TricycleMode.PASAKAY);
        a.getPickup().setBarangay(null);
        assertStatus(400, () -> controller.create(a));
        CreateTricycleGigRequest b = request(TricycleMode.PASAKAY);
        b.getPickup().setBarangay("  ");
        assertStatus(400, () -> controller.create(b));
        CreateTricycleGigRequest c = request(TricycleMode.PASAKAY);
        c.getDropoff().setCity(null);
        assertStatus(400, () -> controller.create(c));
        verify(jobRepo, never()).save(any());
    }

    @Test
    void createTrimsPinBarangay() {
        CreateTricycleGigRequest r = request(TricycleMode.PASAKAY);
        r.getPickup().setBarangay("  San Nicolas ");
        controller.create(r);
        ArgumentCaptor<JobPost> saved = ArgumentCaptor.forClass(JobPost.class);
        verify(jobRepo).save(saved.capture());
        assertEquals("San Nicolas", saved.getValue().getPickupBarangay());
    }

    @Test
    void createRejectsBlankLandmark() {
        CreateTricycleGigRequest a = request(TricycleMode.PASAKAY);
        a.getPickup().setLabel(null);
        assertStatus(400, () -> controller.create(a));
        CreateTricycleGigRequest b = request(TricycleMode.PASAKAY);
        b.getDropoff().setLabel("   ");
        assertStatus(400, () -> controller.create(b));
        verify(jobRepo, never()).save(any());
    }

    @Test
    void createTrimsLandmark() {
        CreateTricycleGigRequest r = request(TricycleMode.PASAKAY);
        r.getPickup().setLabel("  Tapat ng dalidagum ");
        controller.create(r);
        ArgumentCaptor<JobPost> saved = ArgumentCaptor.forClass(JobPost.class);
        verify(jobRepo).save(saved.capture());
        assertEquals("Tapat ng dalidagum", saved.getValue().getPickupLabel());
    }

    @Test
    void createRejectsPabiliMode() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
            () -> controller.create(request("PABILI")));
        assertEquals(400, e.getStatusCode().value());
        assertEquals("Pabili moved to Partner Riders", e.getReason());
        assertStatus(400, () -> controller.create(request("PADELIVER")));
        verify(jobRepo, never()).save(any());
    }

    @Test
    void createRejectsWhenTricycleDisabled() {
        when(settings.isTricycleEnabled()).thenReturn(false);
        assertStatus(409, () -> controller.create(request(TricycleMode.PASAKAY)));
    }

    @Test
    void createRejectsBelowMinRate() {
        CreateTricycleGigRequest r = request(TricycleMode.PASAKAY);
        r.setAmount(10.0);
        assertStatus(400, () -> controller.create(r));
        verify(jobRepo, never()).save(any());
    }

    @Test
    void createPasakaySavesPickupAsHome() {
        controller.create(request(TricycleMode.PASAKAY));
        assertEquals(15.49, user.getHomeLat());
        assertEquals(120.59, user.getHomeLng());
    }

    @Test
    void createSkipsHomePinWhenUserUntickedSave() {
        CreateTricycleGigRequest r = request(TricycleMode.PASAKAY);
        r.setSaveAsHome(false);
        controller.create(r);
        assertNull(user.getHomeLat());
        verify(userRepo, never()).save(any());
    }

    @Test
    void createDoesNotOverwriteExistingHomePin() {
        user.setHomeLat(1.0);
        user.setHomeLng(2.0);
        controller.create(request(TricycleMode.PASAKAY));
        assertEquals(1.0, user.getHomeLat());
        verify(userRepo, never()).save(any());
    }

    @Test
    void createPasakayRejectsPinsUnder50m() {
        CreateTricycleGigRequest r = request(TricycleMode.PASAKAY);
        r.setDropoff(new PinDTO(15.4902, 120.59, "Same", "Banaba", "Bamban")); // ~22 m
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.create(r));
        assertEquals(400, e.getStatusCode().value());
        assertEquals("Pickup and drop-off are less than 50 m apart — move the drop-off pin.", e.getReason());
        verify(jobRepo, never()).save(any());
    }

    @Test
    void feedForbiddenForNonDriver() {
        when(access.activeDriver(user)).thenReturn(Optional.empty());
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.feed(null, 0, 20));
        assertEquals(403, e.getStatusCode().value());
        assertEquals("Only Partner Tricycle drivers can apply", e.getReason());
    }

    @Test
    void feedReturnsDistance() {
        Toda toda = Toda.builder().id(3L).lat(15.0).lng(120.0).build();
        when(access.activeDriver(user)).thenReturn(Optional.of(TricycleDriver.builder().toda(toda).build()));
        JobPost job = JobPost.builder().id(1L).pickupLat(15.0).pickupLng(120.1).build();
        when(jobRepo.findTricycleFeed(eq(3L), isNull(), eq(5L), any())).thenReturn(new PageImpl<>(List.of(job)));

        JobPostDTO dto = controller.feed(null, 0, 20).getContent().get(0);

        assertEquals(10.7, dto.getDistanceKm());
    }
}
