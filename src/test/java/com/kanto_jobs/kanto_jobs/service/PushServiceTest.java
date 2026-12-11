package com.kanto_jobs.kanto_jobs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.domain.Notification;
import com.kanto_jobs.kanto_jobs.domain.PushSubscription;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.PushSubscriptionRepository;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PushServiceTest {
    private final PushSubscriptionRepository repo = mock(PushSubscriptionRepository.class);
    private final ObjectMapper mapper = new ObjectMapper();

    private Notification notification() {
        User u = new User();
        u.setId(7L);
        return Notification.builder().id(1L).user(u).title("t").body("b").link("/x").build();
    }

    private PushSubscription sub() {
        return PushSubscription.builder().id(3L).endpoint("https://fcm.googleapis.com/x").p256dh("k").auth("a").build();
    }

    @Test
    void disabledWithoutKeysSendsNothing() {
        PushService s = new PushService(repo, mapper, "", "", "mailto:a@b.c");
        assertFalse(s.isEnabled());
        assertEquals("", s.getPublicKey());
        s.sendTo(notification());
        verifyNoInteractions(repo);
    }

    @Test
    void malformedKeysAreNotAdvertised() {
        PushService s = new PushService(repo, mapper, "pub", "priv", "mailto:a@b.c");
        s.init();
        assertFalse(s.isEnabled());
        assertEquals("", s.getPublicKey());
    }

    @Test
    void goneSubscriptionIsDeleted()throws Exception {
        PushService s = spy(new PushService(repo, mapper, "pub", "priv", "mailto:a@b.c"));
        when(repo.findByUserId(7L)).thenReturn(List.of(sub()));
        doReturn(410).when(s).send(any(), any());
        s.sendTo(notification());
        verify(repo).deleteByEndpoint("https://fcm.googleapis.com/x");
    }

    @Test
    void sendFailureIsSwallowed() throws Exception {
        PushService s = spy(new PushService(repo, mapper, "pub", "priv", "mailto:a@b.c"));
        when(repo.findByUserId(7L)).thenReturn(List.of(sub()));
        doThrow(new IOException("boom")).when(s).send(any(), any());
        assertDoesNotThrow(() -> s.sendTo(notification()));
        verify(repo, never()).deleteByEndpoint(any());
    }
}
