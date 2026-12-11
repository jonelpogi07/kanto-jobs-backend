package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.dto.MarkReferenceRequest;
import com.kanto_jobs.kanto_jobs.dto.MerchantOrderDTO;
import com.kanto_jobs.kanto_jobs.dto.ReviewTopupRequest;
import com.kanto_jobs.kanto_jobs.service.MerchantOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/merchant-orders")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminMerchantOrderController {
    private final MerchantOrderService orderService;

    @GetMapping
    public Page<MerchantOrderDTO> list(@RequestParam(defaultValue = "all") String queue,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return orderService.adminQueue(queue, page, Math.min(size, 100));
    }

    @PostMapping("/{id}/confirm-payment")
    public MerchantOrderDTO confirmPayment(@PathVariable Long id) { return orderService.confirmPayment(id); }

    @PostMapping("/{id}/reject-payment")
    public MerchantOrderDTO rejectPayment(@PathVariable Long id, @Valid @RequestBody ReviewTopupRequest request) {
        return orderService.rejectPayment(id, request.getNote());
    }

    @PostMapping("/{id}/refund-owed")
    public MerchantOrderDTO refundOwed(@PathVariable Long id) { return orderService.markRefundOwed(id); }

    @PostMapping("/{id}/refunded")
    public MerchantOrderDTO refunded(@PathVariable Long id, @Valid @RequestBody MarkReferenceRequest request) {
        return orderService.markRefunded(id, request.getReference());
    }

    @PostMapping("/{id}/paid-out")
    public MerchantOrderDTO paidOut(@PathVariable Long id, @Valid @RequestBody MarkReferenceRequest request) {
        return orderService.markPaidOut(id, request.getReference());
    }

    @PostMapping("/{id}/payout-due")
    public MerchantOrderDTO payoutDue(@PathVariable Long id) { return orderService.markPayoutDue(id); }
}
