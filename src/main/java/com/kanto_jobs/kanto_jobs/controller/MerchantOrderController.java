package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.service.MerchantOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/merchant-orders")
@RequiredArgsConstructor
public class MerchantOrderController {
    private final MerchantOrderService orderService;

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

    @GetMapping("/{id}")
    public MerchantOrderDTO get(@PathVariable Long id) {
        return orderService.get(id);
    }
}
