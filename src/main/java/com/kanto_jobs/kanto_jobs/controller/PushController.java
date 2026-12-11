package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.PushSubscription;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.PushSubscriptionRepository;
import com.kanto_jobs.kanto_jobs.service.PushEndpointValidator;
import com.kanto_jobs.kanto_jobs.service.PushService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/push")
@RequiredArgsConstructor
public class PushController {
    private final PushService pushService;
    private final PushSubscriptionRepository repository;
    private final CurrentUser currentUser;

    public record Keys(@NotBlank String p256dh, @NotBlank String auth) {}
    public record SubscribeRequest(@NotBlank @jakarta.validation.constraints.Size(max = 1000) String endpoint, @Valid @jakarta.validation.constraints.NotNull Keys keys) {}
    public record UnsubscribeRequest(@NotBlank String endpoint) {}

    @GetMapping("/public-key")
    public Map<String, String> publicKey() {
        currentUser.requireNonAdmin();
        return Map.of("publicKey", pushService.getPublicKey());
    }

    @PostMapping("/subscribe")
    public ResponseEntity<Void> subscribe(@Valid @RequestBody SubscribeRequest req) {
        User user = currentUser.requireNonAdmin();
        if (!PushEndpointValidator.isValid(req.endpoint())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported push endpoint");
        }
        PushSubscription s = repository.findByEndpoint(req.endpoint()).orElseGet(PushSubscription::new);
        s.setUser(user);
        s.setEndpoint(req.endpoint());
        s.setP256dh(req.keys().p256dh());
        s.setAuth(req.keys().auth());
        repository.save(s);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/subscribe")
    public ResponseEntity<Void> unsubscribe(@Valid @RequestBody UnsubscribeRequest req) {
        User user = currentUser.requireNonAdmin();
        repository.findByEndpoint(req.endpoint())
                .filter(s -> s.getUser().getId().equals(user.getId()))
                .ifPresent(repository::delete);
        return ResponseEntity.noContent().build();
    }
}
