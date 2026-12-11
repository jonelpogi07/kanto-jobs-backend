package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.CreateJobPostRequest;
import com.kanto_jobs.kanto_jobs.dto.GigsterServiceRequest;
import com.kanto_jobs.kanto_jobs.dto.UpdateJobPostRequest;
import com.kanto_jobs.kanto_jobs.repository.*;
import com.kanto_jobs.kanto_jobs.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class JobControllerTricycleTest {
    private static final String ERRANDS = "Errands and delivery are handled by Tricycle — post a Pabili instead";

    private final JobPostRepository jobs = mock(JobPostRepository.class);
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final GigsterServiceRepository gigsterServices = mock(GigsterServiceRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final SystemSettingsService settings = mock(SystemSettingsService.class);
    private final MerchantRepository merchants = mock(MerchantRepository.class);
    private final TricycleDispatchService dispatch = mock(TricycleDispatchService.class);
    private final TricycleAccessService access = mock(TricycleAccessService.class);
    private final GigCoinLedgerService ledger = mock(GigCoinLedgerService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final JobController controller = new JobController(jobs, users, applications,
        mock(ReportRepository.class), mock(ReviewRepository.class), currentUser,
        mock(ChatNotificationService.class), merchants, mock(MerchantProductRepository.class),
        mock(ServiceProviderRepository.class), mock(ServicePackageRepository.class), gigsterServices,
        settings, ledger, dispatch, access, mock(com.kanto_jobs.kanto_jobs.service.JobCompletionService.class), mock(org.springframework.context.ApplicationEventPublisher.class),
        mock(com.kanto_jobs.kanto_jobs.service.BlockService.class));

    private final User poster = User.builder().id(1L).firstName("P").build();
    private final User driverUser = User.builder().id(2L).firstName("D").build();
    private final Toda toda = Toda.builder().id(10L).build();
    private final Toda otherToda = Toda.builder().id(11L).build();

    private JobPost tricycleJob(DispatchStage stage) {
        return JobPost.builder().id(5L).poster(poster).tricycleMode(TricycleMode.PASAKAY)
            .dispatchStage(stage).title("Ride").description("d").applicantCount(0)
            .status(JobStatus.OPEN).build();
    }

    private void applyAs(User u, JobPost job, Toda driverToda, boolean offered) {
        when(currentUser.requireNonAdmin()).thenReturn(u);
        when(currentUser.getOrNull()).thenReturn(u);
        when(jobs.findByIdForUpdate(5L)).thenReturn(Optional.of(job));
        TricycleDriver driver = driverToda == null ? null : TricycleDriver.builder().user(u).toda(driverToda).build();
        when(access.activeDriver(u)).thenReturn(Optional.ofNullable(driver));
        when(access.isOfferedTo(job, driverToda == null ? null : driverToda.getId())).thenReturn(offered);
        when(applications.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private static int status(Runnable r) {
        return assertThrows(ResponseStatusException.class, r::run).getStatusCode().value();
    }

    @Test
    void generalFeedExcludesTricycleGigs() throws Exception {
        Method m = JobPostRepository.class.getMethods()[0];
        for (Method c : JobPostRepository.class.getMethods()) if (c.getName().equals("searchOpenJobs")) m = c;
        assertTrue(m.getAnnotation(org.springframework.data.jpa.repository.Query.class)
            .value().contains("j.tricycleMode IS NULL"));
    }

    @Test
    void standardGigWithErrandsRejected() {
        when(currentUser.requireNonAdmin()).thenReturn(poster);
        CreateJobPostRequest req = new CreateJobPostRequest();
        req.setCategory(JobCategory.ERRANDS_DELIVERY);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.create(req));
        assertEquals(400, e.getStatusCode().value());
        assertEquals(ERRANDS, e.getReason());
    }

    @Test
    void nonDriverCannotApplyToTricycle() {
        JobPost job = tricycleJob(DispatchStage.SEQUENTIAL);
        applyAs(driverUser, job, null, false);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.apply(5L, null));
        assertEquals(403, e.getStatusCode().value());
        assertEquals("Only Partner Tricycle drivers can apply", e.getReason());
    }

    @Test
    void driverOfOtherTodaGets409() {
        JobPost job = tricycleJob(DispatchStage.LOCKED);
        job.setDispatchToda(toda);
        applyAs(driverUser, job, otherToda, false);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.apply(5L, null));
        assertEquals(409, e.getStatusCode().value());
        assertEquals("This gig is no longer offered to your TODA", e.getReason());
    }

    @Test
    void driverCannotApplyToOwnGig() {
        JobPost job = tricycleJob(DispatchStage.SEQUENTIAL);
        applyAs(poster, job, toda, true);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.apply(5L, null));
        assertEquals(403, e.getStatusCode().value());
        assertEquals("You can't apply to your own gig", e.getReason());
    }

    @Test
    void firstApplyLocksDispatch() {
        JobPost job = tricycleJob(DispatchStage.SEQUENTIAL);
        job.setDispatchToda(toda);
        applyAs(driverUser, job, toda, true);
        controller.apply(5L, null);
        verify(dispatch).lockOnFirstApply(job, toda);
    }

    @Test
    void applyToCancelledTricycleGigGets409() {
        JobPost job = tricycleJob(DispatchStage.SEQUENTIAL);
        job.setDispatchToda(toda);
        job.setStatus(JobStatus.CANCELLED);
        applyAs(driverUser, job, toda, true);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.apply(5L, null));
        assertEquals(409, e.getStatusCode().value());
        assertEquals("This gig is no longer offered to your TODA", e.getReason());
        verify(dispatch, never()).lockOnFirstApply(any(), any());
    }

    @Test
    void secondApplyKeepsExistingLock() {
        JobPost job = tricycleJob(DispatchStage.LOCKED);
        job.setDispatchToda(toda);
        applyAs(driverUser, job, toda, true);
        when(applications.existsByJobId(5L)).thenReturn(true);
        controller.apply(5L, null);
        verify(dispatch, never()).lockOnFirstApply(any(), any());
    }

    @Test
    void broadcastApplyLocksToApplicantsToda() {
        JobPost job = tricycleJob(DispatchStage.BROADCAST);
        applyAs(driverUser, job, otherToda, true);
        controller.apply(5L, null);
        verify(dispatch).lockOnFirstApply(job, otherToda);
    }

    @Test
    void screeningUsesTricycleFee() {
        JobPost job = tricycleJob(DispatchStage.LOCKED);
        job.setSourceType(GigSourceType.MERCHANT);
        job.setTargetProviderId(3L);
        when(merchants.findById(3L)).thenReturn(Optional.of(Merchant.builder().id(3L).screeningUnlockCost(30).build()));
        when(settings.getTricycleScreeningUnlockCost()).thenReturn(12);
        when(settings.getStandardScreeningUnlockCost()).thenReturn(20);
        when(currentUser.requireNonAdmin()).thenReturn(poster);
        when(jobs.findByIdForUpdate(5L)).thenReturn(Optional.of(job));
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(poster));
        poster.setGigCoins(100);
        when(applications.existsByJobIdAndStatusIn(eq(5L), any())).thenReturn(true);
        controller.screen(5L);
        verify(ledger).debitUser(any(), eq(12), any(), any(), any(), any());
    }

    @Test
    void inviteToTricycleGigRejected() {
        JobPost job = tricycleJob(DispatchStage.LOCKED);
        when(currentUser.requireNonAdmin()).thenReturn(poster);
        when(jobs.findByIdForUpdate(5L)).thenReturn(Optional.of(job));
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
            () -> controller.inviteGigster(5L, Map.of("id", 9)));
        assertEquals(400, e.getStatusCode().value());
        assertEquals("Tricycle gigs can't be sent to gigsters", e.getReason());
    }

    private UpdateJobPostRequest edit() {
        UpdateJobPostRequest r = new UpdateJobPostRequest();
        r.setTitle("New title"); r.setDescription("New desc"); r.setCategory(JobCategory.CLEANING);
        r.setCompensationType(CompensationType.FIXED); r.setAmount(99.0);
        r.setPaymentMethods(List.of(PaymentMethod.CASH)); r.setBarangay("Other"); r.setCity("Other");
        r.setTiming(JobTiming.FLEXIBLE);
        return r;
    }

    @Test
    void tricycleEditBlockedAfterApplicant() {
        JobPost job = tricycleJob(DispatchStage.LOCKED);
        job.setApplicantCount(1);
        when(currentUser.requireNonAdmin()).thenReturn(poster);
        when(jobs.findByIdForUpdate(5L)).thenReturn(Optional.of(job));
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> controller.update(5L, edit()));
        assertEquals(409, e.getStatusCode().value());
        assertEquals("This gig already has applicants", e.getReason());
    }

    @Test
    void tricycleEditIgnoresPins() {
        JobPost job = tricycleJob(DispatchStage.SEQUENTIAL);
        job.setCategory(JobCategory.OTHER);
        job.setBarangay("Orig"); job.setCity("OrigCity"); job.setPickupLat(1.0);
        when(currentUser.requireNonAdmin()).thenReturn(poster);
        when(currentUser.getOrNull()).thenReturn(poster);
        when(jobs.findByIdForUpdate(5L)).thenReturn(Optional.of(job));
        controller.update(5L, edit());
        assertEquals(99.0, job.getAmount());
        assertEquals("New desc", job.getDescription());
        assertEquals(JobCategory.OTHER, job.getCategory());
        assertEquals("Orig", job.getBarangay());
        assertEquals("Ride", job.getTitle());
        assertEquals(TricycleMode.PASAKAY, job.getTricycleMode());
        assertEquals(1.0, job.getPickupLat());
    }

    @Test
    void gigsterServiceWithErrandsSkillRejected() {
        UserController uc = new UserController(currentUser, users, mock(ReviewRepository.class), gigsterServices,
            mock(com.kanto_jobs.kanto_jobs.service.AccountExportService.class),
            mock(com.kanto_jobs.kanto_jobs.service.AccountDeletionService.class), org.mockito.Mockito.mock(com.kanto_jobs.kanto_jobs.service.BlockService.class));
        when(currentUser.requireNonAdmin()).thenReturn(poster);
        GigsterServiceRequest req = new GigsterServiceRequest();
        req.setName("Runner"); req.setSkill(JobCategory.ERRANDS_DELIVERY); req.setRate(10.0);
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> uc.addGigsterService(req));
        assertEquals(400, e.getStatusCode().value());
        assertEquals(ERRANDS, e.getReason());
        assertEquals(400, status(() -> uc.updateGigsterService(1L, req)));
    }

    @Test
    void inferCategoryFallsBackToOther() throws Exception {
        when(gigsterServices.findByOwnerIdOrderBySortOrderAscIdAsc(any())).thenReturn(List.of());
        Method m = JobController.class.getDeclaredMethod("inferCategory", User.class);
        m.setAccessible(true);
        assertEquals(JobCategory.OTHER, m.invoke(controller, poster));
    }

    @Test
    void posterCannotCancelOrderLinkedGigDirectly() {
        JobPost job = tricycleJob(DispatchStage.SEQUENTIAL);
        job.setMerchantOrderId(50L);
        when(currentUser.requireNonAdmin()).thenReturn(poster);
        when(jobs.findByIdForUpdate(5L)).thenReturn(Optional.of(job));
        assertEquals(409, status(() -> controller.cancel(5L)));
        assertEquals(JobStatus.OPEN, job.getStatus());
    }
}
