package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.NotificationMute;
import com.kanto_jobs.kanto_jobs.domain.NotificationMuteId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

public interface NotificationMuteRepository extends JpaRepository<NotificationMute, NotificationMuteId> {
    boolean existsByUserIdAndCategory(Long userId, String category);
    List<NotificationMute> findByUserId(Long userId);
    @Transactional
    void deleteByUserIdAndCategory(Long userId, String category);
    @Transactional
    void deleteByUserId(Long userId);
}
