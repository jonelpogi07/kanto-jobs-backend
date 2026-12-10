package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByThreadIdOrderByCreatedAtAscIdAsc(Long threadId);
    List<ChatMessage> findByThreadIdOrderByCreatedAtDescIdDesc(Long threadId, Pageable pageable);
    List<ChatMessage> findTop10ByThreadIdOrderByCreatedAtDescIdDesc(Long threadId);
    ChatMessage findTop1ByThreadIdOrderByCreatedAtDescIdDesc(Long threadId);
    long countByThreadIdAndReadAtIsNullAndSenderIdNot(Long threadId, Long senderId);
    // Counts sender-less system notices too (stay threads); the derived query above skips NULL senders.
    @org.springframework.data.jpa.repository.Query("SELECT COUNT(m) FROM ChatMessage m WHERE m.threadId = :threadId AND m.readAt IS NULL " +
            "AND (m.sender IS NULL OR m.sender.id <> :userId)")
    long countUnreadForUser(@org.springframework.data.repository.query.Param("threadId") Long threadId,
                            @org.springframework.data.repository.query.Param("userId") Long userId);
    boolean existsByThreadIdAndTypeAndDataContaining(Long threadId, String type, String data);
    List<ChatMessage> findByThreadIdAndIdGreaterThan(Long threadId, Long afterId);
    List<ChatMessage> findByThreadIdAndIdGreaterThanOrderByIdAsc(Long threadId, Long afterId, Pageable pageable);
}