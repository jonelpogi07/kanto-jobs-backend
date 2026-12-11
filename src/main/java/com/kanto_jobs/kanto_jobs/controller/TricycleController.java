package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.CreateTricycleGigRequest;
import com.kanto_jobs.kanto_jobs.dto.JobPostDTO;
import com.kanto_jobs.kanto_jobs.repository.JobPostRepository;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import com.kanto_jobs.kanto_jobs.service.SystemSettingsService;
import com.kanto_jobs.kanto_jobs.service.TricycleAccessService;
import com.kanto_jobs.kanto_jobs.service.TricycleDispatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tricycle")
@RequiredArgsConstructor
public class TricycleController {
    private final CurrentUser currentUser;
    private final SystemSettingsService settings;
    private final TricycleDispatchService dispatchService;
    private final TricycleAccessService accessService;
    private final JobPostRepository jobRepo;
    private final UserRepository userRepo;
    private final JobController jobController;

    @Transactional
    @PostMapping("/gigs")
    public JobPostDTO create(@Valid @RequestBody CreateTricycleGigRequest req) {
        User user = currentUser.requireNonAdmin();
        if (!settings.isTricycleEnabled()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tricycle gigs are currently disabled");
        }
        if (req.getMode() == TricycleMode.PADELIVER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Padeliver gigs are created from a merchant order");
        }
        if (req.getAmount() < settings.getMinGigRate()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "The minimum gig rate is " + settings.getMinGigRate());
        }
        JobController.requireValidSchedule(req.getTiming(), req.getScheduledAt());
        GeoUtil.requireValidPin(req.getPickup().getLat(), req.getPickup().getLng(), true);
        if (req.getDropoff() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Location pin is required");
        }
        GeoUtil.requireValidPin(req.getDropoff().getLat(), req.getDropoff().getLng(), true);
        boolean pasakay = req.getMode() == TricycleMode.PASAKAY;
        if (pasakay && GeoUtil.haversineKm(req.getPickup().getLat(), req.getPickup().getLng(),
                req.getDropoff().getLat(), req.getDropoff().getLng()) * 1000 < 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Pickup and drop-off are less than 50 m apart — move the drop-off pin.");
        }
        requirePlace(req.getPickup(), "pickup");
        requirePlace(req.getDropoff(), "drop-off");
        jobController.validateImages(req.getImages());

        String title = req.getTitle() != null && !req.getTitle().isBlank() ? req.getTitle().trim()
            : req.getMode() == TricycleMode.PASAKAY
                ? "Pasakay: Brgy. " + req.getPickup().getBarangay() + " → Brgy. " + req.getDropoff().getBarangay()
                : "Pabili: " + req.getDescription().substring(0, Math.min(40, req.getDescription().length()));
        JobPost job = JobPost.builder()
            .title(title.length() <= 120 ? title : title.substring(0, 120))
            .description(req.getDescription())
            .category(JobCategory.ERRANDS_DELIVERY)
            .compensationType(CompensationType.FIXED)
            .amount(req.getAmount())
            .paymentMethods(req.getPaymentMethods() != null && !req.getPaymentMethods().isEmpty()
                ? req.getPaymentMethods() : List.of(PaymentMethod.CASH))
            .barangay(req.getPickup().getBarangay())
            .city(req.getPickup().getCity())
            .landmark(req.getLandmark())
            .timing(req.getTiming() != null ? req.getTiming() : JobTiming.FLEXIBLE)
            .scheduledAt(req.getScheduledAt())
            .images(req.getImages())
            .isNegotiable(Boolean.TRUE.equals(req.getIsNegotiable()))
            .poster(user)
            .status(JobStatus.OPEN)
            .sourceType(GigSourceType.STANDARD)
            .visibility(GigVisibility.PUBLIC)
            .gigPostCost(0)
            .isScreened(false)
            .tricycleMode(req.getMode())
            .pickupLat(req.getPickup().getLat()).pickupLng(req.getPickup().getLng())
            .pickupLabel(req.getPickup().getLabel())
            .pickupBarangay(req.getPickup().getBarangay()).pickupCity(req.getPickup().getCity())
            .dropoffLat(req.getDropoff().getLat()).dropoffLng(req.getDropoff().getLng())
            .dropoffLabel(req.getDropoff().getLabel())
            .dropoffBarangay(req.getDropoff().getBarangay()).dropoffCity(req.getDropoff().getCity())
            .build();
        dispatchService.start(job);
        jobRepo.save(job);
        if (!Boolean.FALSE.equals(req.getSaveAsHome()) && (user.getHomeLat() == null || user.getHomeLng() == null)) {
            var home = pasakay ? req.getPickup() : req.getDropoff();
            user.setHomeLat(home.getLat());
            user.setHomeLng(home.getLng());
            userRepo.save(user);
        }
        return jobController.toDto(job, user);
    }

    /** Every pin needs a barangay, city and landmark; drivers read places, not coordinates. Trims them in place. */
    private static void requirePlace(com.kanto_jobs.kanto_jobs.dto.PinDTO pin, String side) {
        String barangay = pin.getBarangay() == null ? "" : pin.getBarangay().trim();
        String city = pin.getCity() == null ? "" : pin.getCity().trim();
        if (barangay.isEmpty() || city.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose the barangay and city for the " + side + ".");
        }
        String landmark = pin.getLabel() == null ? "" : pin.getLabel().trim();
        if (landmark.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Add a landmark for the " + side + ".");
        }
        pin.setBarangay(barangay);
        pin.setCity(city);
        pin.setLabel(landmark);
    }

    @Transactional(readOnly = true)
    @GetMapping("/feed")
    public Page<JobPostDTO> feed(@RequestParam(required = false) TricycleMode mode,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "20") int size) {
        User user = currentUser.requireNonAdmin();
        TricycleDriver driver = accessService.activeDriver(user).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Partner Tricycle drivers can apply"));
        Toda toda = driver.getToda();
        return jobRepo.findTricycleFeed(toda.getId(), mode, user.getId(),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50)))
            .map(j -> {
                JobPostDTO dto = jobController.toDto(j, user);
                dto.setDistanceKm(Math.round(GeoUtil.haversineKm(toda.getLat(), toda.getLng(),
                    j.getPickupLat(), j.getPickupLng()) * 10) / 10.0);
                return dto;
            });
    }
}
