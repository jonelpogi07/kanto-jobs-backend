package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.mapper.UserMapper;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import com.kanto_jobs.kanto_jobs.security.JwtService;
import com.kanto_jobs.kanto_jobs.service.GigCoinLedgerService;
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;
import com.kanto_jobs.kanto_jobs.domain.TransactionType;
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
    private final SystemSettingsService systemSettingsService;
    private final GigCoinLedgerService gigCoinLedgerService;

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
        if (req.getHomeLat() == null && req.getHomeLng() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set your home location to finish signing up");
        }
        com.kanto_jobs.kanto_jobs.common.GeoUtil.requireValidPin(req.getHomeLat(), req.getHomeLng(), true);
        int freeCoins = systemSettingsService.getNewAccountFreeGigCoins();
        User u = User.builder().email(req.getEmail()).password(passwordEncoder.encode(req.getPassword()))
            .firstName(req.getFirstName()).lastName(req.getLastName()).phone(req.getPhone())
            .barangay(req.getBarangay()).city(req.getCity())
            .homeLat(req.getHomeLat()).homeLng(req.getHomeLng())
            .gigCoins(freeCoins).build();
        userRepository.save(u);
        gigCoinLedgerService.creditUser(u, freeCoins, TransactionType.SIGNUP_BONUS,
            "Welcome bonus: " + freeCoins + " free GigCoins", null, "system");
        return build(u);
    }

    @PostMapping("/forgot-password")
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        // No reset flow exists yet; 501 tells the client the truth instead of faking success.
        throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED,
            "Password reset is not available yet. Contact support to reset your password.");
    }

    private AuthResponse build(User u) {
        return AuthResponse.builder().accessToken(jwtService.issue(u)).tokenType("Bearer")
            .expiresIn(jwtService.getExpiryMs()).user(UserMapper.toDto(u)).build();
    }
}