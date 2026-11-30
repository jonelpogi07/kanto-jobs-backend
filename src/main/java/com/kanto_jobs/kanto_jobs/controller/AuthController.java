package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.mapper.UserMapper;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import com.kanto_jobs.kanto_jobs.security.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        User u = userRepository.findByEmail(req.getEmail()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid credentials"));
        if (!passwordEncoder.matches(req.getPassword(), u.getPassword())) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid credentials");
        return build(u);
    }

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        if (userRepository.existsByEmail(req.getEmail())) throw new ResponseStatusException(HttpStatus.CONFLICT, "email exists");
        if (req.getPhone() != null && !req.getPhone().isBlank() && userRepository.existsByPhone(req.getPhone().trim())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Phone number is already registered");
        User u = User.builder().email(req.getEmail()).password(passwordEncoder.encode(req.getPassword()))
            .firstName(req.getFirstName()).lastName(req.getLastName()).phone(req.getPhone())
            .barangay(req.getBarangay()).city(req.getCity()).gigCoins(2).build();
        userRepository.save(u);
        return build(u);
    }

    @PostMapping("/forgot-password")
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        // For security, always return 200 even if email doesn't exist to prevent enumeration
        User user = userRepository.findByEmail(req.getEmail()).orElse(null);
        if (user != null) {
            // TODO: Send password reset email with token
            // For now, we just acknowledge the request
        }
    }

    private AuthResponse build(User u) {
        return AuthResponse.builder().accessToken(jwtService.issue(u)).tokenType("Bearer")
            .expiresIn(jwtService.getExpiryMs()).user(UserMapper.toDto(u)).build();
    }
}