package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.domain.Merchant;
import com.kanto_jobs.kanto_jobs.domain.MerchantCategory;
import com.kanto_jobs.kanto_jobs.domain.ServiceCategory;
import com.kanto_jobs.kanto_jobs.domain.ServiceProvider;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.AdminCatalogPartnerDTO;
import com.kanto_jobs.kanto_jobs.dto.UpdateCatalogPartnerModerationRequest;
import com.kanto_jobs.kanto_jobs.repository.*;
import com.kanto_jobs.kanto_jobs.service.ChatNotificationService;
import com.kanto_jobs.kanto_jobs.service.NotificationService;
import com.kanto_jobs.kanto_jobs.domain.NotificationType;
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;
import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AdminControllerTest {
    private final NotificationService notifications = mock(NotificationService.class);

    @Test
    void merchantModerationUpdatesVerificationAndActiveState() {
        MerchantRepository merchants = mock(MerchantRepository.class);
        MerchantProductRepository products = mock(MerchantProductRepository.class);
        Merchant merchant = Merchant.builder()
            .id(5L)
            .owner(User.builder().id(12L).email("owner@example.com").firstName("Kai").lastName("Santos").build())
            .name("Kai's Kitchen")
            .categories(java.util.Set.of(MerchantCategory.FOOD))
            .barangay("Bamban")
            .city("Tarlac")
            .isOpen(true)
            .isVerified(false)
            .isActive(true)
            .build();
        when(merchants.findById(5L)).thenReturn(Optional.of(merchant));
        when(merchants.save(merchant)).thenReturn(merchant);
        when(products.countByMerchantId(5L)).thenReturn(3L);
        AdminController controller = controller(merchants, products, mock(ServiceProviderRepository.class),
            mock(ServicePackageRepository.class));
        UpdateCatalogPartnerModerationRequest request = new UpdateCatalogPartnerModerationRequest();
        request.setIsVerified(true);
        request.setIsActive(false);

        AdminCatalogPartnerDTO result = controller.moderateMerchant(5L, request);

        assertEquals(true, merchant.getIsVerified());
        assertEquals(false, merchant.getIsActive());
        assertEquals(3L, result.getCatalogItemCount());
        assertEquals("Kai Santos", result.getOwnerName());
        verify(notifications).notify(eq(merchant.getOwner()), isNull(), eq(NotificationType.ACCOUNT), anyString(),
            anyString(), eq("/merchant-dashboard"), eq("verified-merchant:5"));
    }

    @Test
    void verifyingAnAlreadyVerifiedMerchantDoesNotNotify() {
        MerchantRepository merchants = mock(MerchantRepository.class);
        Merchant merchant = Merchant.builder().id(5L).owner(User.builder().id(12L).build()).name("Kai's Kitchen")
            .categories(java.util.Set.of(MerchantCategory.FOOD)).isVerified(true).isActive(true).build();
        when(merchants.findById(5L)).thenReturn(Optional.of(merchant));
        when(merchants.save(merchant)).thenReturn(merchant);
        AdminController controller = controller(merchants, mock(MerchantProductRepository.class),
            mock(ServiceProviderRepository.class), mock(ServicePackageRepository.class));
        UpdateCatalogPartnerModerationRequest request = new UpdateCatalogPartnerModerationRequest();
        request.setIsVerified(true);
        request.setIsActive(true);
        controller.moderateMerchant(5L, request);
        request.setIsVerified(false); // un-verifying notifies nobody either
        controller.moderateMerchant(5L, request);
        verifyNoInteractions(notifications);
    }

    @Test
    void serviceProviderModerationUpdatesVerificationAndActiveState() {
        ServiceProviderRepository providers = mock(ServiceProviderRepository.class);
        ServicePackageRepository packages = mock(ServicePackageRepository.class);
        ServiceProvider provider = ServiceProvider.builder()
            .id(7L)
            .owner(User.builder().id(13L).email("provider@example.com").firstName("Sam").lastName("Lee").build())
            .name("Sam's Cleaning")
            .category(ServiceCategory.CLEANING)
            .barangay("Bamban")
            .city("Tarlac")
            .isAvailable(true)
            .isVerified(false)
            .isActive(true)
            .build();
        when(providers.findById(7L)).thenReturn(Optional.of(provider));
        when(providers.save(provider)).thenReturn(provider);
        when(packages.countByProviderId(7L)).thenReturn(2L);
        AdminController controller = controller(mock(MerchantRepository.class),
            mock(MerchantProductRepository.class), providers, packages);
        UpdateCatalogPartnerModerationRequest request = new UpdateCatalogPartnerModerationRequest();
        request.setIsVerified(true);
        request.setIsActive(true);

        AdminCatalogPartnerDTO result = controller.moderateServiceProvider(7L, request);

        assertEquals(true, provider.getIsVerified());
        assertEquals(true, provider.getIsActive());
        assertEquals(2L, result.getCatalogItemCount());
        verify(notifications).notify(eq(provider.getOwner()), isNull(), eq(NotificationType.ACCOUNT), anyString(),
            anyString(), eq("/service-dashboard"), eq("verified-service-provider:7"));
    }

    @Test
    void todaModerationWritesAuditEntry() {
        var approvals = mock(com.kanto_jobs.kanto_jobs.service.TricycleApprovalService.class);
        var audit = mock(com.kanto_jobs.kanto_jobs.service.AdminAuditService.class);
        var toda = com.kanto_jobs.kanto_jobs.domain.Toda.builder().id(4L).president(User.builder().id(1L).build()).build();
        when(approvals.adminModerateToda(eq(4L), any(), eq("admin@example.com"))).thenReturn(toda);
        AdminController c = controller(mock(MerchantRepository.class), mock(MerchantProductRepository.class),
            mock(ServiceProviderRepository.class), mock(ServicePackageRepository.class), mock(SystemSettingsService.class), approvals, audit);
        var req = new com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest();
        req.setAction(com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action.APPROVE);
        c.moderateToda(4L, req);
        verify(audit).record(eq("MODERATE_TODA"), eq("TODA"), eq(4L), contains("APPROVE"));
    }

    @Test
    void driverModerationWritesAuditEntry() {
        var approvals = mock(com.kanto_jobs.kanto_jobs.service.TricycleApprovalService.class);
        var audit = mock(com.kanto_jobs.kanto_jobs.service.AdminAuditService.class);
        var d = com.kanto_jobs.kanto_jobs.domain.TricycleDriver.builder().id(6L).user(User.builder().id(2L).build())
            .toda(com.kanto_jobs.kanto_jobs.domain.Toda.builder().id(4L).build()).build();
        when(approvals.adminModerateDriver(eq(6L), any(), eq("admin@example.com"))).thenReturn(d);
        AdminController c = controller(mock(MerchantRepository.class), mock(MerchantProductRepository.class),
            mock(ServiceProviderRepository.class), mock(ServicePackageRepository.class), mock(SystemSettingsService.class), approvals, audit);
        var req = new com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest();
        req.setAction(com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest.Action.REJECT);
        req.setReason("x");
        c.moderateTricycleDriver(6L, req);
        verify(audit).record(eq("MODERATE_TRICYCLE_DRIVER"), eq("TRICYCLE_DRIVER"), eq(6L), contains("REJECT"));
    }

    @Test
    void tricycleSettingsUpdate() {
        SystemSettingsService service = realSettingsService();
        AdminController controller = controller(mock(MerchantRepository.class), mock(MerchantProductRepository.class),
            mock(ServiceProviderRepository.class), mock(ServicePackageRepository.class), service);
        com.kanto_jobs.kanto_jobs.dto.UpdateSystemSettingsRequest request = new com.kanto_jobs.kanto_jobs.dto.UpdateSystemSettingsRequest();
        request.setTricycleScreeningUnlockCost(15);
        request.setTricycleDispatchMinutes(3);
        request.setTricycleMaxRadiusKm(8.0);
        request.setTricycleEnabled(false);

        com.kanto_jobs.kanto_jobs.dto.SystemSettingsDTO dto = controller.updateSettings(request);

        assertEquals(15, service.getTricycleScreeningUnlockCost());
        assertEquals(3, service.getTricycleDispatchMinutes());
        assertEquals(8.0, service.getTricycleMaxRadiusKm());
        assertEquals(false, service.isTricycleEnabled());
        assertEquals(15, dto.getTricycleScreeningUnlockCost());
        assertEquals(8.0, dto.getTricycleMaxRadiusKm());
    }

    @Test
    void tricycleFeeBelowTenRejected() {
        SystemSettingsService service = realSettingsService();
        AdminController controller = controller(mock(MerchantRepository.class), mock(MerchantProductRepository.class),
            mock(ServiceProviderRepository.class), mock(ServicePackageRepository.class), service);
        com.kanto_jobs.kanto_jobs.dto.UpdateSystemSettingsRequest request = new com.kanto_jobs.kanto_jobs.dto.UpdateSystemSettingsRequest();
        request.setTricycleScreeningUnlockCost(9);

        org.springframework.web.server.ResponseStatusException ex = org.junit.jupiter.api.Assertions.assertThrows(
            org.springframework.web.server.ResponseStatusException.class, () -> controller.updateSettings(request));

        assertEquals(400, ex.getStatusCode().value());
        assertEquals("Tricycle screening fee must be at least 10 GigCoins", ex.getReason());
        assertEquals(10, service.getTricycleScreeningUnlockCost());
    }

    @Test
    void adminTodasFiltersByName() {
        TodaRepository repo = mock(TodaRepository.class);
        var empty = org.springframework.data.domain.Page.<com.kanto_jobs.kanto_jobs.domain.Toda>empty();
        when(repo.findByNameContainingIgnoreCase(any(), any())).thenReturn(empty);
        when(repo.findByStatusAndNameContainingIgnoreCase(any(), any(), any())).thenReturn(empty);
        when(repo.findAll(any(org.springframework.data.domain.Pageable.class))).thenReturn(empty);
        AdminController c = controller(mock(MerchantRepository.class), mock(MerchantProductRepository.class),
            mock(ServiceProviderRepository.class), mock(ServicePackageRepository.class), mock(SystemSettingsService.class),
            mock(com.kanto_jobs.kanto_jobs.service.TricycleApprovalService.class),
            mock(com.kanto_jobs.kanto_jobs.service.AdminAuditService.class), repo);

        c.todas(null, " sample ", 0);
        verify(repo).findByNameContainingIgnoreCase(eq("sample"), any());
        verify(repo, never()).findByStatusAndNameContainingIgnoreCase(any(), any(), any());
        verify(repo, never()).findAll(any(org.springframework.data.domain.Pageable.class));
        verify(repo, never()).findByStatus(any(), any(org.springframework.data.domain.Pageable.class));
        clearInvocations(repo);

        c.todas(com.kanto_jobs.kanto_jobs.domain.TodaStatus.APPROVED, "x", 0);
        verify(repo).findByStatusAndNameContainingIgnoreCase(eq(com.kanto_jobs.kanto_jobs.domain.TodaStatus.APPROVED), eq("x"), any());
        verify(repo, never()).findByNameContainingIgnoreCase(any(), any());
        verify(repo, never()).findAll(any(org.springframework.data.domain.Pageable.class));
        verify(repo, never()).findByStatus(any(), any(org.springframework.data.domain.Pageable.class));
        clearInvocations(repo);

        c.todas(null, "  ", 0);
        verify(repo).findAll(any(org.springframework.data.domain.Pageable.class));
        verify(repo, never()).findByNameContainingIgnoreCase(any(), any());
        verify(repo, never()).findByStatusAndNameContainingIgnoreCase(any(), any(), any());
        verify(repo, never()).findByStatus(any(), any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void qrUrlsMustBeOurUploads() {
        SystemSettingsService service = realSettingsService();
        AdminController controller = controller(mock(MerchantRepository.class), mock(MerchantProductRepository.class),
            mock(ServiceProviderRepository.class), mock(ServicePackageRepository.class), service);
        for (String bad : new String[]{"javascript:alert(1)", "https://evil.example/qr.png"}) {
            var gcash = new com.kanto_jobs.kanto_jobs.dto.UpdateSystemSettingsRequest();
            gcash.setGcashQrUrl(bad);
            assertEquals(400, org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.web.server.ResponseStatusException.class, () -> controller.updateSettings(gcash))
                .getStatusCode().value());
            var display = new com.kanto_jobs.kanto_jobs.dto.UpdateSystemSettingsRequest();
            display.setDisplayQrUrl(bad);
            assertEquals(400, org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.web.server.ResponseStatusException.class, () -> controller.updateSettings(display))
                .getStatusCode().value());
        }
    }

    @Test
    void qrUrlsMayBeOmittedOrBlankOrOurs() {
        SystemSettingsService service = realSettingsService();
        AdminController controller = controller(mock(MerchantRepository.class), mock(MerchantProductRepository.class),
            mock(ServiceProviderRepository.class), mock(ServicePackageRepository.class), service);
        var request = new com.kanto_jobs.kanto_jobs.dto.UpdateSystemSettingsRequest();
        request.setGcashQrUrl("");
        request.setDisplayQrUrl("https://res.cloudinary.com/db0yi0ryw/image/upload/qr.png");
        controller.updateSettings(request);
        controller.updateSettings(new com.kanto_jobs.kanto_jobs.dto.UpdateSystemSettingsRequest());
    }

    private SystemSettingsService realSettingsService() {
        SystemSettingsRepository repo = mock(SystemSettingsRepository.class);
        when(repo.findFirstByOrderByIdAsc()).thenAnswer(i -> Optional.of(
            com.kanto_jobs.kanto_jobs.domain.SystemSettings.builder().build()));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        return new SystemSettingsService(repo);
    }

    private AdminController controller(MerchantRepository merchants,
                                        MerchantProductRepository products,
                                        ServiceProviderRepository providers,
                                        ServicePackageRepository packages) {
        return controller(merchants, products, providers, packages, mock(SystemSettingsService.class));
    }

    private AdminController controller(MerchantRepository merchants,
                                        MerchantProductRepository products,
                                        ServiceProviderRepository providers,
                                        ServicePackageRepository packages,
                                        SystemSettingsService settings) {
        return controller(merchants, products, providers, packages, settings,
            mock(com.kanto_jobs.kanto_jobs.service.TricycleApprovalService.class),
            mock(com.kanto_jobs.kanto_jobs.service.AdminAuditService.class));
    }

    private AdminController controller(MerchantRepository merchants,
                                        MerchantProductRepository products,
                                        ServiceProviderRepository providers,
                                        ServicePackageRepository packages,
                                        SystemSettingsService settings,
                                        com.kanto_jobs.kanto_jobs.service.TricycleApprovalService approvals,
                                        com.kanto_jobs.kanto_jobs.service.AdminAuditService audit) {
        return controller(merchants, products, providers, packages, settings, approvals, audit, mock(TodaRepository.class));
    }

    private AdminController controller(MerchantRepository merchants,
                                        MerchantProductRepository products,
                                        ServiceProviderRepository providers,
                                        ServicePackageRepository packages,
                                        SystemSettingsService settings,
                                        com.kanto_jobs.kanto_jobs.service.TricycleApprovalService approvals,
                                        com.kanto_jobs.kanto_jobs.service.AdminAuditService audit,
                                        TodaRepository todas) {
        CurrentUser currentUser = mock(CurrentUser.class);
        when(currentUser.get()).thenReturn(User.builder().email("admin@example.com").build());
        return new AdminController(
            mock(UserRepository.class),
            mock(JobPostRepository.class),
            mock(ApplicationRepository.class),
            mock(ReportRepository.class),
            mock(AppealRepository.class),
            mock(ChatNotificationService.class),
            merchants,
            products,
            providers,
            packages,
            settings,
            mock(com.kanto_jobs.kanto_jobs.service.GigCoinLedgerService.class),
            mock(com.kanto_jobs.kanto_jobs.service.GigCoinRefundService.class),
            audit,
            currentUser,
            mock(GigsterServiceRepository.class),
            approvals,
            todas,
            mock(TricycleDriverRepository.class),
            mock(PropertyRepository.class),
            mock(StayBookingRepository.class),
            mock(GigCoinTransactionRepository.class),
            notifications,
            mock(com.kanto_jobs.kanto_jobs.repository.PartnerRiderRepository.class)
        );
    }
}
