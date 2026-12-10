package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.domain.TransactionType;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.RegisterRequest;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import com.kanto_jobs.kanto_jobs.security.JwtService;
import com.kanto_jobs.kanto_jobs.service.GigCoinLedgerService;
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerTest {

    @Test
    void registerWorksWithoutPin() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        SystemSettingsService settings = mock(SystemSettingsService.class);
        GigCoinLedgerService ledger = mock(GigCoinLedgerService.class);
        AuthController controller = controller(users, encoder, settings, ledger);
        when(users.existsByEmail(anyString())).thenReturn(false);
        when(encoder.encode(anyString())).thenReturn("hash");
        when(settings.getNewAccountFreeGigCoins()).thenReturn(0);

        controller.register(registerRequest());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertEquals(null, saved.getValue().getHomeLat());
        assertEquals(null, saved.getValue().getHomeLng());
        assertEquals("Anupul", saved.getValue().getBarangay());
        verify(ledger).creditUser(any(), eq(0), eq(TransactionType.SIGNUP_BONUS), anyString(), eq(null), eq("system"));
    }

    private static AuthController controller(UserRepository users, PasswordEncoder encoder,
                                            SystemSettingsService settings, GigCoinLedgerService ledger) {
        JwtService jwt = mock(JwtService.class);
        when(jwt.issue(any())).thenReturn("token");
        when(jwt.getExpiryMs()).thenReturn(1000L);
        return new AuthController(users, encoder, jwt, settings, ledger);
    }

    private static RegisterRequest registerRequest() {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("new@example.com");
        req.setPassword("password123");
        req.setFirstName("New");
        req.setLastName("User");
        req.setBarangay("Anupul");
        req.setCity("Bamban");
        return req;
    }
}
