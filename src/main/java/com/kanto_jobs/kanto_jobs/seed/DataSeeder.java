package com.kanto_jobs.kanto_jobs.seed;

import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.domain.Role;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SystemSettingsService systemSettingsService;

    @Override
    public void run(String... args) {
        systemSettingsService.getOrCreate();
        User admin = userRepository.findByEmail("jonel@kantojobs.ph")
            .orElseGet(() -> User.builder()
                .email("jonel@kantojobs.ph")
                .password(passwordEncoder.encode("password123"))
                .firstName("Jonel")
                .lastName("Dela Cruz")
                .gigCoins(100)
                .role(Role.ADMIN)
                .enabled(true)
                .build());
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        userRepository.save(admin);
    }
}