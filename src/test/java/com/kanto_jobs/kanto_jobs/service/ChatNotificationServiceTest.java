package com.kanto_jobs.kanto_jobs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.domain.Application;
import com.kanto_jobs.kanto_jobs.domain.ChatMessage;
import com.kanto_jobs.kanto_jobs.domain.JobPost;
import com.kanto_jobs.kanto_jobs.domain.Property;
import com.kanto_jobs.kanto_jobs.domain.StayBooking;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.ChatMessageRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class ChatNotificationServiceTest {
    @Test
    void applicationAndInvitationAcceptanceNoticesAreSystemMessagesAndIdempotent() throws Exception {
        ChatMessageRepository repository = mock(ChatMessageRepository.class);
        when(repository.existsByThreadIdAndTypeAndDataContaining(eq(45L), eq("system"), anyString()))
            .thenReturn(false, true, false, true);
        ChatNotificationService service = new ChatNotificationService(repository, new ObjectMapper());
        User gigster = User.builder().id(15L).firstName("Kai").lastName("Santos").build();
        JobPost job = JobPost.builder().id(8L).title("Garden cleanup").build();
        Application application = Application.builder().id(45L).applicant(gigster).job(job).build();

        service.postApplicationNotice(application);
        service.postApplicationNotice(application);
        service.postInvitationAcceptedNotice(application);
        service.postInvitationAcceptedNotice(application);

        ArgumentCaptor<ChatMessage> saved = ArgumentCaptor.forClass(ChatMessage.class);
        verify(repository, times(2)).save(saved.capture());
        assertEquals("system", saved.getAllValues().get(0).getType());
        assertEquals("Kai Santos applied to \"Garden cleanup\".", saved.getAllValues().get(0).getBody());
        assertEquals("application:45", new ObjectMapper().readTree(saved.getAllValues().get(0).getData()).get("eventKey").asText());
        assertEquals("Kai Santos accepted your invitation for \"Garden cleanup\".", saved.getAllValues().get(1).getBody());
        assertEquals("invitation-accepted:45", new ObjectMapper().readTree(saved.getAllValues().get(1).getData()).get("eventKey").asText());
    }

    @Test
    void threadRangesDoNotOverlap() {
        long gig = ChatNotificationService.gigThreadId(5L);
        long stay = ChatNotificationService.stayThreadId(5L);
        assertTrue(ChatNotificationService.isGigThread(gig));
        assertFalse(ChatNotificationService.isGigThread(stay));
        assertTrue(ChatNotificationService.isStayThread(stay));
        assertFalse(ChatNotificationService.isStayThread(gig));
        assertFalse(ChatNotificationService.isGigThread(-7L));
        assertFalse(ChatNotificationService.isStayThread(-7L));
        assertFalse(ChatNotificationService.isGigThread(null));
    }

    @Test
    void stayNoticeIsOneSystemMessageInTheStayThread() {
        ChatMessageRepository repository = mock(ChatMessageRepository.class);
        ChatNotificationService service = new ChatNotificationService(repository, new ObjectMapper());
        Property property = Property.builder().id(3L).name("Villa").build();
        StayBooking booking = StayBooking.builder().id(12L).property(property).build();

        service.postStayNotice(booking, "Gina booked Deluxe \u00D72.");

        ArgumentCaptor<ChatMessage> saved = ArgumentCaptor.forClass(ChatMessage.class);
        verify(repository).save(saved.capture());
        assertEquals(ChatNotificationService.stayThreadId(12L), saved.getValue().getThreadId());
        assertEquals("system", saved.getValue().getType());
        assertEquals("Gina booked Deluxe \u00D72.", saved.getValue().getBody());
    }

    @Test
    void hireOfferAcceptanceSaysOfferNotInvitation() {
        ChatMessageRepository repository = mock(ChatMessageRepository.class);
        ChatNotificationService service = new ChatNotificationService(repository, new ObjectMapper());
        User gigster = User.builder().id(15L).firstName("Kai").lastName("Santos").build();
        JobPost job = JobPost.builder().id(8L).title("Garden cleanup").build();
        service.postOfferAcceptedNotice(Application.builder().id(45L).applicant(gigster).job(job).build());
        ArgumentCaptor<ChatMessage> saved = ArgumentCaptor.forClass(ChatMessage.class);
        verify(repository).save(saved.capture());
        assertEquals("Kai Santos accepted your offer for \"Garden cleanup\".", saved.getValue().getBody());
    }
}
