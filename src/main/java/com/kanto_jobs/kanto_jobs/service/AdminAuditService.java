package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.AdminAction;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.AdminActionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAuditService {
    private final AdminActionRepository repo;
    private final CurrentUser currentUser;

    @Transactional
    public void record(String action, String targetType, Long targetId, String details) {
        User actor = currentUser.getOrNull();
        repo.save(AdminAction.builder()
            .actor(actor != null ? actor.getEmail() : "system")
            .action(action)
            .targetType(targetType)
            .targetId(targetId)
            .details(details)
            .build());
    }
}
