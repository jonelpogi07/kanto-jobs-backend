package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.service.MerchantOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/merchant-orders")
@RequiredArgsConstructor
public class MerchantOrderController {
    private final MerchantOrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MerchantOrderDTO place(@Valid @RequestBody CreateMerchantOrderRequest request) {
        return orderService.place(request);
    }

    @GetMapping("/mine")
    public Page<MerchantOrderDTO> mine(@RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return orderService.mine(page, size);
    }

    @GetMapping("/store")
    public Page<MerchantOrderDTO> store(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return orderService.merchantOrders(page, size);
    }

    @PostMapping("/{id}/accept")
    public MerchantOrderDTO accept(@PathVariable Long id) { return orderService.accept(id); }

    @PostMapping("/{id}/decline")
    public MerchantOrderDTO decline(@PathVariable Long id, @Valid @RequestBody DeclineMerchantOrderRequest request) {
        return orderService.decline(id, request.getReason());
    }

    @PostMapping("/{id}/preparing")
    public MerchantOrderDTO preparing(@PathVariable Long id) { return orderService.markPreparing(id); }

    @PostMapping("/{id}/picked-up")
    public MerchantOrderDTO pickedUp(@PathVariable Long id) { return orderService.markPickedUp(id); }

    @GetMapping("/{id}")
    public MerchantOrderDTO get(@PathVariable Long id) {
        return orderService.get(id);
    }

    @PostMapping("/{id}/cancel")
    public MerchantOrderDTO cancel(@PathVariable Long id) {
        return orderService.cancelByClient(id);
    }

    @PostMapping("/{id}/report")
    public ReportDTO report(@PathVariable Long id, @Valid @RequestBody ReportMerchantOrderRequest request) {
        return orderService.report(id, request);
    }
}
