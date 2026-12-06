package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.*;
import com.kanto_jobs.kanto_jobs.service.ApplicationAccessService;
import com.kanto_jobs.kanto_jobs.service.ChatNotificationService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

class ApplicationControllerTest {

    private static final User poster = User.builder().id(10L).firstName("Client").lastName("Cruz").build();
    private static final User gigster = User.builder().id(11L).firstName("Gigster").lastName("Reyes").build();

    private static final class Fixture {
        final ApplicationRepository applications = mock(ApplicationRepository.class);
        final JobPostRepository jobs = mock(JobPostRepository.class);
        final ApplicationAccessService access = mock(ApplicationAccessService.class);
        final ChatNotificationService notifications = mock(ChatNotificationService.class);
        final ApplicationController controller = new ApplicationController(
            applications, jobs, mock(UserRepository.class), mock(ReportRepository.class),
            mock(ReviewRepository.class), access, notifications);
        final JobPost job = JobPost.builder()
            .id(8L).title("Garden cleanup").poster(poster)
            .status(JobStatus.OPEN).isScreened(true).amount(1500.0).build();
        final Application application;

        Fixture(ApplicationStatus status) {
            application = Application.builder().id(45L).job(job).applicant(gigster).status(status).build();
            when(applications.save(application)).thenReturn(application);
            when(jobs.save(job)).thenReturn(job);
        }
    }

    @Test
    void acceptingAnInvitationJoinsTheScreeningPoolWithoutHiring() {
        Fixture f = new Fixture(ApplicationStatus.INVITED);
        when(f.access.getApplicationForApplicantForUpdate(45L)).thenReturn(f.application);

        f.controller.respondInvitation(45L, Map.of("response", "accept"));

        assertEquals(ApplicationStatus.PENDING, f.application.getStatus());
        assertEquals(JobStatus.OPEN, f.job.getStatus());
        assertNull(f.job.getAcceptedApplicationId());
        verify(f.notifications).postInvitationAcceptedNotice(f.application);
    }

    @Test
    void acceptingAnOfferHiresTheGigster() {
        Fixture f = new Fixture(ApplicationStatus.OFFERED);
        when(f.access.getApplicationForApplicantForUpdate(45L)).thenReturn(f.application);

        f.controller.respondInvitation(45L, Map.of("response", "accept"));

        assertEquals(ApplicationStatus.ACCEPTED, f.application.getStatus());
        assertEquals(JobStatus.IN_PROGRESS, f.job.getStatus());
        assertEquals(45L, f.job.getAcceptedApplicationId());
        verify(f.notifications).postInvitationAcceptedNotice(f.application);
    }

    @Test
    void acceptingTheQuotationRaisesTheBudgetAndSendsAnOffer() {
        Fixture f = new Fixture(ApplicationStatus.PENDING);
        f.application.setQuoteAmount(1800.0);
        when(f.access.getApplicationForPoster(45L)).thenReturn(f.application);
        when(f.jobs.findByIdForUpdate(8L)).thenReturn(java.util.Optional.of(f.job));

        f.controller.acceptQuotation(45L);

        assertEquals(1800.0, f.job.getAmount());
        assertEquals(1500.0, f.application.getAgreedFromAmount());
        assertEquals(ApplicationStatus.OFFERED, f.application.getStatus());
        assertEquals(JobStatus.OPEN, f.job.getStatus());
        verify(f.notifications).postOfferNotice(f.application);
    }

    @Test
    void gigsterDecliningQuotationOfferRestoresTheBudget() {
        Fixture f = new Fixture(ApplicationStatus.OFFERED);
        f.application.setQuoteAmount(1800.0);
        f.application.setAgreedFromAmount(1500.0);
        f.job.setAmount(1800.0);
        when(f.access.getApplicationForApplicantForUpdate(45L)).thenReturn(f.application);

        f.controller.respondInvitation(45L, Map.of("response", "decline"));

        assertEquals(ApplicationStatus.REJECTED, f.application.getStatus());
        assertEquals(1500.0, f.job.getAmount());
        assertNull(f.application.getAgreedFromAmount());
    }

    @Test
    void gigsterWithdrawingQuotationOfferRestoresTheBudget() {
        Fixture f = new Fixture(ApplicationStatus.OFFERED);
        f.application.setQuoteAmount(1800.0);
        f.application.setAgreedFromAmount(1500.0);
        f.job.setAmount(1800.0);
        when(f.access.getApplicationForApplicantForUpdate(45L)).thenReturn(f.application);
        when(f.jobs.findByIdForUpdate(8L)).thenReturn(java.util.Optional.of(f.job));

        f.controller.cancel(45L);

        assertEquals(ApplicationStatus.CANCELLED, f.application.getStatus());
        assertEquals(1500.0, f.job.getAmount());
        assertNull(f.application.getAgreedFromAmount());
    }

    @Test
    void clientRetractingQuotationOfferRestoresTheBudget() {
        Fixture f = new Fixture(ApplicationStatus.OFFERED);
        f.application.setQuoteAmount(1800.0);
        f.application.setAgreedFromAmount(1500.0);
        f.job.setAmount(1800.0);
        when(f.access.getApplicationForPoster(45L)).thenReturn(f.application);

        f.controller.decline(45L);

        assertEquals(ApplicationStatus.REJECTED, f.application.getStatus());
        assertEquals(1500.0, f.job.getAmount());
        assertNull(f.application.getAgreedFromAmount());
    }

    @Test
    void gigsterAcceptingQuotationOfferKeepsThePricePermanent() {
        Fixture f = new Fixture(ApplicationStatus.OFFERED);
        f.application.setQuoteAmount(1800.0);
        f.application.setAgreedFromAmount(1500.0);
        f.job.setAmount(1800.0);
        when(f.access.getApplicationForApplicantForUpdate(45L)).thenReturn(f.application);

        f.controller.respondInvitation(45L, Map.of("response", "accept"));

        assertEquals(ApplicationStatus.ACCEPTED, f.application.getStatus());
        assertEquals(JobStatus.IN_PROGRESS, f.job.getStatus());
        assertEquals(45L, f.job.getAcceptedApplicationId());
        assertEquals(1800.0, f.job.getAmount());

        // A withdrawal after acceptance must not revert the agreed price.
        when(f.jobs.findByIdForUpdate(8L)).thenReturn(java.util.Optional.of(f.job));
        f.controller.cancel(45L);

        assertEquals(ApplicationStatus.CANCELLED, f.application.getStatus());
        assertEquals(JobStatus.CANCELLED, f.job.getStatus());
        assertEquals(1800.0, f.job.getAmount());
        assertEquals(1500.0, f.application.getAgreedFromAmount());
    }

    @Test
    void posterAcceptingSendsAnOfferAndLeavesTheGigOpen() {
        Fixture f = new Fixture(ApplicationStatus.SCREENING);
        when(f.access.getApplicationForPoster(45L)).thenReturn(f.application);
        when(f.access.currentUser()).thenReturn(poster);
        when(f.jobs.findByIdForUpdate(8L)).thenReturn(java.util.Optional.of(f.job));

        f.controller.accept(45L);

        assertEquals(ApplicationStatus.OFFERED, f.application.getStatus());
        assertEquals(JobStatus.OPEN, f.job.getStatus());
        assertNull(f.job.getAcceptedApplicationId());
        verify(f.notifications).postOfferNotice(f.application);
    }
}
