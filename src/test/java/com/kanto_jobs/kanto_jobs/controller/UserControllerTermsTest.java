package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.LegalConstants;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.AcceptTermsRequest;
import com.kanto_jobs.kanto_jobs.dto.UserDTO;
import com.kanto_jobs.kanto_jobs.repository.GigsterServiceRepository;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import com.kanto_jobs.kanto_jobs.service.AccountDeletionService;
import com.kanto_jobs.kanto_jobs.service.AccountExportService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserControllerTermsTest {
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final UserRepository users = mock(UserRepository.class);
    private final GigsterServiceRepository services = mock(GigsterServiceRepository.class);
    private final UserController controller = new UserController(currentUser, users,
        mock(com.kanto_jobs.kanto_jobs.repository.ReviewRepository.class), services,
        mock(AccountExportService.class), mock(AccountDeletionService.class), org.mockito.Mockito.mock(com.kanto_jobs.kanto_jobs.service.BlockService.class));

    @Test
    void acceptTermsCurrentVersionUpdatesUser() {
        User u = User.builder().id(1L).build();
        when(currentUser.get()).thenReturn(u);
        when(services.findByOwnerIdOrderBySortOrderAscIdAsc(1L)).thenReturn(List.of());

        UserDTO dto = controller.acceptTerms(new AcceptTermsRequest(LegalConstants.CURRENT_LEGAL_VERSION));

        assertEquals(LegalConstants.CURRENT_LEGAL_VERSION, u.getAcceptedTermsVersion());
        assertNotNull(u.getAcceptedTermsAt());
        assertEquals(LegalConstants.CURRENT_LEGAL_VERSION, dto.getAcceptedTermsVersion());
        verify(users).save(u);
    }

    @Test
    void acceptTermsWrongVersionReturns400() {
        when(currentUser.get()).thenReturn(User.builder().id(1L).build());
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
            () -> controller.acceptTerms(new AcceptTermsRequest("2020-01-01")));
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
        verify(users, never()).save(any());
    }
}
