package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByThreadIdOrderByCreatedAtAscIdAsc(Long threadId);
    List<ChatMessage> findTop10ByThreadIdOrderByCreatedAtDescIdDesc(Long threadId);
    boolean existsByThreadIdAndTypeAndDataContaining(Long threadId, String type, String data);
    List<ChatMessage> findByThreadIdAndIdGreaterThan(Long threadId, Long afterId);
}