package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.Role;
import com.kanto_jobs.kanto_jobs.domain.StayBooking;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.CreateStayRequest;
import com.kanto_jobs.kanto_jobs.dto.StayBookingDTO;
import com.kanto_jobs.kanto_jobs.mapper.StayMapper;
import com.kanto_jobs.kanto_jobs.repository.StayBookingRepository;
import com.kanto_jobs.kanto_jobs.service.StayBookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/stays")
@RequiredArgsConstructor
public class StayController {
    private final StayBookingService bookingService;
    private final StayBookingRepository bookingRepo;
    private final CurrentUser currentUser;

    @PostMapping
    public StayBookingDTO book(@Valid @RequestBody CreateStayRequest request) {
        return bookingService.book(currentUser.requireNonAdmin(), request);
    }

    @GetMapping("/mine")
    @Transactional(readOnly = true)
    public List<StayBookingDTO> mine() {
        return bookingRepo.findByGuestIdOrderByCheckInDesc(currentUser.requireNonAdmin().getId())
                .stream().map(StayMapper::toDto).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public StayBookingDTO get(@PathVariable Long id) {
        StayBooking booking = bookingRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        User viewer = currentUser.get();
        if (viewer.getRole() != Role.ADMIN && !viewer.getId().equals(booking.getGuest().getId())
                && !viewer.getId().equals(booking.getProperty().getOwner().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return StayMapper.toDto(booking);
    }
}
