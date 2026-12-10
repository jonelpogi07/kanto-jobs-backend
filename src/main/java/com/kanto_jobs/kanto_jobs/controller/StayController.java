package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.domain.Role;
import com.kanto_jobs.kanto_jobs.domain.StayBooking;
import com.kanto_jobs.kanto_jobs.domain.StayStatus;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.dto.CancelStayRequest;
import com.kanto_jobs.kanto_jobs.dto.CreateStayRequest;
import com.kanto_jobs.kanto_jobs.dto.StayBookingDTO;
import com.kanto_jobs.kanto_jobs.mapper.StayMapper;
import com.kanto_jobs.kanto_jobs.repository.StayBookingRepository;
import com.kanto_jobs.kanto_jobs.service.StayBookingService;
import com.kanto_jobs.kanto_jobs.service.StayLifecycleService;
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
    private final StayLifecycleService lifecycleService;
    private final StayBookingRepository bookingRepo;
    private final CurrentUser currentUser;

    @PostMapping
    public StayBookingDTO book(@Valid @RequestBody CreateStayRequest request) {
        return bookingService.book(currentUser.requireNonAdmin(), request);
    }

    /** Guest by default; role=owner lists every stay across the user's properties, soonest check-in first. */
    @GetMapping("/mine")
    @Transactional(readOnly = true)
    public List<StayBookingDTO> mine(@RequestParam(defaultValue = "guest") String role,
                                     @RequestParam(required = false) StayStatus status) {
        User user = currentUser.requireNonAdmin();
        List<StayBooking> list = "owner".equalsIgnoreCase(role)
                ? bookingRepo.findByPropertyOwnerIdOrderByCheckInAsc(user.getId())
                : bookingRepo.findByGuestIdOrderByCheckInDesc(user.getId());
        return list.stream()
                .filter(b -> status == null || b.getStatus() == status)
                .map(StayMapper::toDto).toList();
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

    /** The same endpoint serves both sides: the guest cancels their booking, the owner cancels with a reason. */
    @PostMapping("/{id}/cancel")
    public StayBookingDTO cancel(@PathVariable Long id,
                                 @RequestBody(required = false) CancelStayRequest request) {
        User user = currentUser.requireNonAdmin();
        StayBooking booking = bookingRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (booking.getGuest().getId().equals(user.getId())) {
            lifecycleService.cancelByGuest(user, id);
        } else if (booking.getProperty().getOwner().getId().equals(user.getId())) {
            lifecycleService.cancelByOwner(user, id, request == null ? null : request.getReason());
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return StayMapper.toDto(bookingRepo.findById(id).orElseThrow());
    }

    @PostMapping("/{id}/check-in")
    public StayBookingDTO checkIn(@PathVariable Long id) {
        lifecycleService.checkIn(currentUser.requireNonAdmin(), id);
        return StayMapper.toDto(bookingRepo.findById(id).orElseThrow());
    }

    @PostMapping("/{id}/complete")
    public StayBookingDTO complete(@PathVariable Long id) {
        lifecycleService.complete(currentUser.requireNonAdmin(), id);
        return StayMapper.toDto(bookingRepo.findById(id).orElseThrow());
    }

    @PostMapping("/{id}/no-show")
    public StayBookingDTO noShow(@PathVariable Long id) {
        lifecycleService.noShow(currentUser.requireNonAdmin(), id);
        return StayMapper.toDto(bookingRepo.findById(id).orElseThrow());
    }
}
