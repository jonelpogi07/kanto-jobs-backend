package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.Notification;
import com.kanto_jobs.kanto_jobs.domain.NotificationType;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository repository;
    private final ApplicationEventPublisher publisher;

    /** Saves a notification for {@code to}; no-op for a null recipient, the actor themself, or a repeated eventKey. */
    @Transactional
    public void notify(User to, User actor, NotificationType type, String title, String body, String link, String eventKey) {
        if (to == null || (actor != null && to.getId() != null && to.getId().equals(actor.getId()))) return;
        if (eventKey != null && repository.existsByUserIdAndEventKey(to.getId(), eventKey)) return;
        Notification saved = repository.save(Notification.builder()
                .user(to).type(type.name()).title(title).body(body).link(link)
                .eventKey(eventKey).createdAt(ManilaTime.now()).build());
        publisher.publishEvent(new NotificationCreatedEvent(saved.getId()));
    }
}
