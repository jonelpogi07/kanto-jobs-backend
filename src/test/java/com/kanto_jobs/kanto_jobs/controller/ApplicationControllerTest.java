package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.repository.*;
import com.kanto_jobs.kanto_jobs.service.ApplicationAccessService;
import com.kanto_jobs.kanto_jobs.service.ChatNotificationService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ApplicationControllerTest {
    @Test
    void acceptingInvitationAcceptsTheGigAndPostsSystemNotice() {
        ApplicationRepository applicationRepository = mock(ApplicationRepository.class);
        JobPostRepository jobRepository = mock(JobPostRepository.class);
        User poster = User.builder().id(10L).firstName("Client").build();
        User gigster = User.builder().id(11L).firstName("Gigster").build();
        JobPost job = JobPost.builder()
            .id(8L)
            .title("Garden cleanup")
            .poster(poster)
            .status(JobStatus.OPEN)
            .isScreened(true)
            .build();
        Application application = Application.builder()
            .id(45L)
            .job(job)
            .applicant(gigster)
            .status(ApplicationStatus.INVITED)
            .build();
        ApplicationAccessService accessService = mock(ApplicationAccessService.class);
        ChatNotificationService notifications = mock(ChatNotificationService.class);
        ApplicationController controller = new ApplicationController(
            applicationRepository,
            jobRepository,
            mock(UserRepository.class),
            mock(ReportRepository.class),
            mock(ReviewRepository.class),
            accessService,
            notifications);
        when(accessService.getApplicationForApplicantForUpdate(45L)).thenReturn(application);
        when(applicationRepository.save(application)).thenReturn(application);
        when(jobRepository.save(job)).thenReturn(job);

        controller.respondInvitation(45L, Map.of("response", "accept"));

        assertEquals(ApplicationStatus.ACCEPTED, application.getStatus());
        assertEquals(JobStatus.IN_PROGRESS, job.getStatus());
        assertEquals(45L, job.getAcceptedApplicationId());
        verify(notifications).postInvitationAcceptedNotice(application);
    }
}
