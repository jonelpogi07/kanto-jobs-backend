package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.Application;
import com.kanto_jobs.kanto_jobs.domain.JobPost;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.*;
import com.kanto_jobs.kanto_jobs.service.ChatNotificationService;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class JobControllerTest {
    @Test
    void applyingPersistsTheApplicationSystemNotice() {
        JobPostRepository jobRepository = mock(JobPostRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        ApplicationRepository applicationRepository = mock(ApplicationRepository.class);
        ReportRepository reportRepository = mock(ReportRepository.class);
        ReviewRepository reviewRepository = mock(ReviewRepository.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        ChatNotificationService notifications = mock(ChatNotificationService.class);
        JobController controller = new JobController(
            jobRepository, userRepository, applicationRepository, reportRepository, reviewRepository,
            currentUser, notifications);
        User gigster = User.builder().id(15L).firstName("Kai").lastName("Santos").build();
        JobPost job = JobPost.builder().id(8L).title("Garden cleanup").build();
        when(currentUser.requireNonAdmin()).thenReturn(gigster);
        when(jobRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(job));
        AtomicReference<Application> created = new AtomicReference<>();
        when(applicationRepository.findFirstByJobIdAndApplicantIdAndStatusInOrderByCreatedAtDesc(
            eq(8L), eq(15L), anyCollection())).thenAnswer(invocation -> Optional.ofNullable(created.get()));
        when(applicationRepository.save(any())).thenAnswer(invocation -> {
            Application application = invocation.getArgument(0);
            application.setId(45L);
            created.set(application);
            return application;
        });

        controller.apply(8L, Map.of("pitch", "Available this weekend"));
        controller.apply(8L, Map.of("pitch", "Available this weekend"));

        verify(applicationRepository, times(1)).save(any());
        verify(jobRepository, times(1)).save(job);
        verify(notifications, times(1)).postApplicationNotice(argThat(application ->
            application.getId().equals(45L)
                && application.getApplicant().equals(gigster)
                && application.getJob().equals(job)));
    }
}
