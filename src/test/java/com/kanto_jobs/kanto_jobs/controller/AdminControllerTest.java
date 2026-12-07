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
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;
import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AdminControllerTest {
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
    }

    private AdminController controller(MerchantRepository merchants,
                                        MerchantProductRepository products,
                                        ServiceProviderRepository providers,
                                        ServicePackageRepository packages) {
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
                        mock(SystemSettingsService.class),
            mock(com.kanto_jobs.kanto_jobs.service.GigCoinLedgerService.class),
            mock(com.kanto_jobs.kanto_jobs.service.GigCoinRefundService.class),
            mock(com.kanto_jobs.kanto_jobs.service.AdminAuditService.class),
            mock(CurrentUser.class),
            mock(GigsterServiceRepository.class)
        );
    }
}
