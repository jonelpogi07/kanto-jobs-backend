package com.kanto_jobs.kanto_jobs.service;

import com.kanto_jobs.kanto_jobs.common.UploadUrl;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.common.TricycleFormat;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.DriverReviewRequest;
import com.kanto_jobs.kanto_jobs.dto.RegisterTodaRequest;
import com.kanto_jobs.kanto_jobs.dto.TricycleDriverRequest;
import com.kanto_jobs.kanto_jobs.dto.TricycleModerationRequest;
import com.kanto_jobs.kanto_jobs.repository.TodaRepository;
import com.kanto_jobs.kanto_jobs.repository.TricycleDriverRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class TricycleApprovalService {
    private final TodaRepository todas;
    private final TricycleDriverRepository drivers;

    private static ResponseStatusException conflict(String m) {
        return new ResponseStatusException(HttpStatus.CONFLICT, m);
    }

    /** Normalises plate/body/license and enforces uniqueness; excludeId is the row being edited (-1 for new). */
    private String[] checkVehicle(Long todaId, String plate, String body, String license, Long excludeId) {
        String p = TricycleFormat.normalizePlate(plate);
        String b = TricycleFormat.normalizeBodyNumber(body);
        String l = TricycleFormat.normalizeLicenseNumber(license);
        if (drivers.existsByTodaIdAndBodyNumberAndStatusNotAndIdNot(todaId, b, TricycleDriverStatus.REJECTED, excludeId))
            throw conflict("Body number already used in this TODA");
        if (drivers.existsByPlateNumberAndStatusNotAndIdNot(p, TricycleDriverStatus.REJECTED, excludeId))
            throw conflict("Plate number already registered");
        return new String[]{p, b, l};
    }

    private void requireUniqueName(String name, String city, Long excludeId) {
        if (todas.existsByNameIgnoreCaseAndCityIgnoreCaseAndIdNot(name.trim(), city.trim(), excludeId))
            throw duplicateToda(city);
    }

    private static ResponseStatusException duplicateToda(String city) {
        return conflict("A TODA with this name already exists in " + city.trim());
    }

    /** Flushes now so a racing unique-index violation surfaces here and maps to a 409. */
    private Toda saveToda(Toda toda, String city) {
        try {
            return todas.saveAndFlush(toda);
        } catch (DataIntegrityViolationException e) {
            Throwable c = e.getMostSpecificCause();
            if ((e.getMessage() != null && e.getMessage().contains("uk_toda_name_city"))
                    || (c.getMessage() != null && c.getMessage().contains("uk_toda_name_city")))
                throw duplicateToda(city);
            throw e;
        }
    }

    @Transactional
    public Toda registerToda(User president, RegisterTodaRequest req) {
        if (todas.findByPresidentId(president.getId()).isPresent() || drivers.findByUserId(president.getId()).isPresent())
            throw conflict("You already have a TODA or driver profile");
        GeoUtil.requireValidPin(req.getLat(), req.getLng(), true);
        requireTodaLinks(req);
        requireUniqueName(req.getName(), req.getCity(), -1L);
        // A brand-new TODA has no drivers yet, so only the plate needs a global check.
        String[] v = checkVehicle(-1L, req.getPlateNumber(), req.getBodyNumber(), req.getLicenseNumber(), -1L);
        Toda toda = Toda.builder().president(president).status(TodaStatus.PENDING).build();
        applyTodaFields(toda, req);
        toda = saveToda(toda, req.getCity());
        drivers.save(TricycleDriver.builder().user(president).toda(toda).licenseNumber(v[2])
                .licenseUrl(req.getLicenseUrl()).plateNumber(v[0]).bodyNumber(v[1])
                .status(TricycleDriverStatus.PENDING_ADMIN).build());
        return toda;
    }

    private static void requireTodaLinks(RegisterTodaRequest r) {
        UploadUrl.requireUploadUrl(r.getLtfrbPermitUrl(), true);
        UploadUrl.requireUploadUrl(r.getLicenseUrl(), true);
    }

    private void applyTodaFields(Toda t, RegisterTodaRequest r) {
        t.setName(r.getName().trim());
        t.setBarangay(r.getBarangay().trim());
        t.setCity(r.getCity().trim());
        t.setLat(r.getLat());
        t.setLng(r.getLng());
        t.setLtfrbPermitNumber(r.getLtfrbPermitNumber().trim());
        t.setLtfrbPermitUrl(r.getLtfrbPermitUrl());
        t.setUpdatedAt(ManilaTime.now());
    }

    @Transactional
    public Toda resubmitToda(User president, RegisterTodaRequest req) {
        Toda toda = todas.findByPresidentId(president.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No TODA found"));
        // Editing an approved/suspended TODA would sidestep admin review.
        if (toda.getStatus() != TodaStatus.PENDING && toda.getStatus() != TodaStatus.REJECTED)
            throw conflict("This application can't be changed now");
        GeoUtil.requireValidPin(req.getLat(), req.getLng(), true);
        requireTodaLinks(req);
        requireUniqueName(req.getName(), req.getCity(), toda.getId());
        TricycleDriver pd = drivers.findByUserId(president.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No driver profile found"));
        String[] v = checkVehicle(toda.getId(), req.getPlateNumber(), req.getBodyNumber(), req.getLicenseNumber(), pd.getId());
        applyTodaFields(toda, req);
        pd.setLicenseNumber(v[2]);
        pd.setLicenseUrl(req.getLicenseUrl());
        pd.setPlateNumber(v[0]);
        pd.setBodyNumber(v[1]);
        pd.setUpdatedAt(ManilaTime.now());
        if (toda.getStatus() == TodaStatus.REJECTED) {
            toda.setStatus(TodaStatus.PENDING);
            toda.setRejectionReason(null);
            pd.setStatus(TricycleDriverStatus.PENDING_ADMIN);
            pd.setRejectedBy(null);
            pd.setRejectionReason(null);
        }
        drivers.save(pd);
        return saveToda(toda, req.getCity());
    }

    private Toda requireApprovedToda(Long todaId) {
        Toda t = todaId == null ? null : todas.findById(todaId).orElse(null);
        if (t == null || t.getStatus() != TodaStatus.APPROVED) throw conflict("Choose an approved TODA");
        return t;
    }

    @Transactional
    public TricycleDriver applyAsDriver(User user, TricycleDriverRequest req) {
        if (drivers.findByUserId(user.getId()).isPresent() || todas.findByPresidentId(user.getId()).isPresent())
            throw conflict("You already have a TODA or driver profile");
        UploadUrl.requireUploadUrl(req.getLicenseUrl(), true);
        Toda toda = requireApprovedToda(req.getTodaId());
        String[] v = checkVehicle(toda.getId(), req.getPlateNumber(), req.getBodyNumber(), req.getLicenseNumber(), -1L);
        return drivers.save(TricycleDriver.builder().user(user).toda(toda).licenseNumber(v[2])
                .licenseUrl(req.getLicenseUrl()).plateNumber(v[0]).bodyNumber(v[1])
                .status(TricycleDriverStatus.PENDING_TODA).build());
    }

    @Transactional
    public TricycleDriver resubmitDriver(User user, TricycleDriverRequest req) {
        TricycleDriver d = drivers.findByUserId(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No driver profile found"));
        if (d.getStatus() == TricycleDriverStatus.APPROVED || d.getStatus() == TricycleDriverStatus.SUSPENDED
                || d.getToda().getPresident().getId().equals(user.getId()))
            throw conflict("This application can't be changed now");
        UploadUrl.requireUploadUrl(req.getLicenseUrl(), true);
        Toda toda = requireApprovedToda(req.getTodaId());
        String[] v = checkVehicle(toda.getId(), req.getPlateNumber(), req.getBodyNumber(), req.getLicenseNumber(), d.getId());
        d.setToda(toda);
        d.setLicenseNumber(v[2]);
        d.setLicenseUrl(req.getLicenseUrl());
        d.setPlateNumber(v[0]);
        d.setBodyNumber(v[1]);
        d.setStatus(TricycleDriverStatus.PENDING_TODA);
        d.setRejectedBy(null);
        d.setRejectionReason(null);
        d.setUpdatedAt(ManilaTime.now());
        return drivers.save(d);
    }

    @Transactional
    public TricycleDriver presidentReview(User president, Long driverId, DriverReviewRequest req) {
        Toda mine = todas.findByPresidentId(president.getId())
                .filter(t -> t.getStatus() == TodaStatus.APPROVED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Only an approved TODA president can review drivers"));
        TricycleDriver d = drivers.findById(driverId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Driver not found"));
        if (!d.getToda().getId().equals(mine.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This driver is not in your TODA");
        String reason = req.getReason() == null ? null : req.getReason().trim();
        if (req.getAction() != DriverReviewRequest.Action.APPROVE && (reason == null || reason.isEmpty()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A reason is required");
        TricycleDriverStatus s = d.getStatus();
        switch (req.getAction()) {
            case APPROVE -> {
                if (s != TricycleDriverStatus.PENDING_TODA) throw conflict("This application can't be changed now");
                d.setStatus(TricycleDriverStatus.PENDING_ADMIN);
            }
            case REJECT -> {
                if (s != TricycleDriverStatus.PENDING_TODA) throw conflict("This application can't be changed now");
                d.setStatus(TricycleDriverStatus.REJECTED);
                d.setRejectedBy(RejectedBy.TODA);
                d.setRejectionReason(reason);
            }
            case SUSPEND -> {
                if (s != TricycleDriverStatus.APPROVED || d.getUser().getId().equals(president.getId()))
                    throw conflict("This application can't be changed now");
                d.setStatus(TricycleDriverStatus.SUSPENDED);
                d.setRejectionReason(reason);
            }
        }
        d.setTodaReviewedAt(ManilaTime.now());
        d.setUpdatedAt(ManilaTime.now());
        return drivers.save(d);
    }

    private static String requireReasonUnlessLenient(TricycleModerationRequest req) {
        String reason = req.getReason() == null ? null : req.getReason().trim();
        boolean needs = req.getAction() == TricycleModerationRequest.Action.REJECT
                || req.getAction() == TricycleModerationRequest.Action.SUSPEND;
        if (needs && (reason == null || reason.isEmpty()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A reason is required");
        return reason == null || reason.isEmpty() ? null : reason;
    }

    private static void requireState(boolean ok) {
        if (!ok) throw conflict("This application can't be changed now");
    }

    @Transactional
    public Toda adminModerateToda(Long todaId, TricycleModerationRequest req, String adminEmail) {
        Toda t = todas.findById(todaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "TODA not found"));
        String reason = requireReasonUnlessLenient(req);
        TodaStatus s = t.getStatus();
        TricycleDriver pd = drivers.findByUserId(t.getPresident().getId()).orElse(null);
        var now = ManilaTime.now();
        switch (req.getAction()) {
            case APPROVE -> {
                requireState(s == TodaStatus.PENDING);
                t.setStatus(TodaStatus.APPROVED);
                t.setRejectionReason(null);
                if (pd != null) approveDriver(pd, adminEmail, now);
            }
            case REJECT -> {
                requireState(s == TodaStatus.PENDING);
                t.setStatus(TodaStatus.REJECTED);
                t.setRejectionReason(reason);
                if (pd != null) {
                    pd.setStatus(TricycleDriverStatus.REJECTED);
                    pd.setRejectedBy(RejectedBy.ADMIN);
                    pd.setRejectionReason(reason);
                    stampAdmin(pd, adminEmail, now);
                }
            }
            case SUSPEND -> {
                requireState(s == TodaStatus.APPROVED);
                t.setStatus(TodaStatus.SUSPENDED);
                t.setRejectionReason(reason);
            }
            case REINSTATE -> {
                requireState(s == TodaStatus.SUSPENDED);
                t.setStatus(TodaStatus.APPROVED);
                t.setRejectionReason(null);
            }
        }
        t.setReviewedBy(adminEmail);
        t.setReviewedAt(now);
        t.setUpdatedAt(now);
        if (pd != null) drivers.save(pd);
        return todas.save(t);
    }

    private static void stampAdmin(TricycleDriver d, String adminEmail, java.time.LocalDateTime now) {
        d.setAdminReviewedBy(adminEmail);
        d.setAdminReviewedAt(now);
        d.setUpdatedAt(now);
    }

    private static void approveDriver(TricycleDriver d, String adminEmail, java.time.LocalDateTime now) {
        d.setStatus(TricycleDriverStatus.APPROVED);
        d.setRejectedBy(null);
        d.setRejectionReason(null);
        stampAdmin(d, adminEmail, now);
    }

    @Transactional
    public TricycleDriver adminModerateDriver(Long driverId, TricycleModerationRequest req, String adminEmail) {
        TricycleDriver d = drivers.findById(driverId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Driver not found"));
        String reason = requireReasonUnlessLenient(req);
        TricycleDriverStatus s = d.getStatus();
        var now = ManilaTime.now();
        switch (req.getAction()) {
            case APPROVE -> {
                requireState(s == TricycleDriverStatus.PENDING_ADMIN);
                approveDriver(d, adminEmail, now);
            }
            case REJECT -> {
                requireState(s == TricycleDriverStatus.PENDING_TODA || s == TricycleDriverStatus.PENDING_ADMIN);
                d.setStatus(TricycleDriverStatus.REJECTED);
                d.setRejectedBy(RejectedBy.ADMIN);
                d.setRejectionReason(reason);
            }
            case SUSPEND -> {
                requireState(s == TricycleDriverStatus.APPROVED);
                d.setStatus(TricycleDriverStatus.SUSPENDED);
                d.setRejectionReason(reason);
            }
            case REINSTATE -> {
                requireState(s == TricycleDriverStatus.SUSPENDED);
                d.setStatus(TricycleDriverStatus.APPROVED);
                d.setRejectionReason(null);
            }
        }
        stampAdmin(d, adminEmail, now);
        return drivers.save(d);
    }
}
