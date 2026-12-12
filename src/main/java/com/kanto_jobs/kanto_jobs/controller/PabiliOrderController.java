package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.service.PabiliOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pabili-orders")
@RequiredArgsConstructor
public class PabiliOrderController {
    private final PabiliOrderService service;

    @PostMapping
    public PabiliOrderDTO place(@Valid @RequestBody CreatePabiliOrderRequest request) { return service.place(request); }

    @GetMapping("/mine")
    public Page<PabiliOrderDTO> mine(@RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        return service.mine(page, size);
    }

    @GetMapping("/{id}")
    public PabiliOrderDTO get(@PathVariable Long id) { return service.get(id); }

    @PostMapping("/{id}/cancel")
    public PabiliOrderDTO cancel(@PathVariable Long id) { return service.cancelByClient(id); }

    @PostMapping("/{id}/accept")
    public PabiliOrderDTO accept(@PathVariable Long id) { return service.accept(id); }

    @PostMapping("/{id}/drop")
    public PabiliOrderDTO drop(@PathVariable Long id) { return service.drop(id); }

    @PostMapping("/{id}/payment")
    public PabiliOrderDTO payment(@PathVariable Long id, @Valid @RequestBody SubmitPaymentRequest request) {
        return service.submitPayment(id, request);
    }

    @PostMapping("/{id}/confirm-payment")
    public PabiliOrderDTO confirmPayment(@PathVariable Long id) { return service.confirmPayment(id); }

    @PostMapping("/{id}/not-received")
    public PabiliOrderDTO notReceived(@PathVariable Long id) { return service.notReceived(id); }

    @PostMapping("/{id}/receipt")
    public PabiliOrderDTO receipt(@PathVariable Long id, @Valid @RequestBody PabiliReceiptRequest request) {
        return service.receipt(id, request);
    }

    @PostMapping("/{id}/delivered")
    public PabiliOrderDTO delivered(@PathVariable Long id) { return service.delivered(id); }
}
