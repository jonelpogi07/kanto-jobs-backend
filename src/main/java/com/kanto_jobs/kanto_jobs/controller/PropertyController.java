package com.kanto_jobs.kanto_jobs.controller;

import com.kanto_jobs.kanto_jobs.common.CurrentUser;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.common.UploadUrl;
import com.kanto_jobs.kanto_jobs.domain.*;
import com.kanto_jobs.kanto_jobs.dto.*;
import com.kanto_jobs.kanto_jobs.mapper.PropertyMapper;
import com.kanto_jobs.kanto_jobs.repository.*;
import com.kanto_jobs.kanto_jobs.service.StayAvailabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/v1/properties")
@RequiredArgsConstructor
public class PropertyController {
    // shortcut: capacity checks look 3 years ahead (assumed booking window), widen if bookings can be made further out.
    private static final int HORIZON_YEARS = 3;

    private final PropertyRepository propertyRepo;
    private final RoomTypeRepository roomRepo;
    private final RoomBlockRepository blockRepo;
    private final StayBookingRepository bookingRepo;
    private final StayAvailabilityService availability;
    private final CurrentUser currentUser;

    @GetMapping("/mine")
    @Transactional(readOnly = true)
    public List<PropertyDTO> mine() {
        Long ownerId = currentUser.requireNonAdmin().getId();
        return propertyRepo.findByOwnerIdOrderByIdDesc(ownerId).stream().map(this::toDto).toList();
    }

    @PostMapping
    @Transactional
    public PropertyDTO create(@Valid @RequestBody CreatePropertyRequest request) {
        User owner = currentUser.requireNonAdmin();
        validate(request);
        Property property = Property.builder().owner(owner).build();
        apply(property, request);
        return toDto(propertyRepo.save(property));
    }

    @PutMapping("/{id}")
    @Transactional
    public PropertyDTO update(@PathVariable Long id, @Valid @RequestBody UpdatePropertyRequest request) {
        Property property = getOwnedProperty(id);
        validate(request);
        if (Boolean.FALSE.equals(request.getIsActive())) {
            requireNoFutureBookings(bookingRepo.existsFutureByPropertyId(id, ManilaTime.today()));
        }
        apply(property, request);
        if (request.getIsActive() != null) property.setIsActive(request.getIsActive());
        return toDto(propertyRepo.save(property));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        Property property = getOwnedProperty(id);
        requireNoFutureBookings(bookingRepo.existsFutureByPropertyId(id, ManilaTime.today()));
        if (bookingRepo.existsByPropertyId(id)) { // FKs cascade, so a hard delete would erase booking history
            property.setIsActive(false);
            property.setUpdatedAt(ManilaTime.now());
            propertyRepo.save(property);
        } else {
            propertyRepo.delete(property);
        }
    }

    @PostMapping("/{id}/rooms")
    @Transactional
    public RoomTypeDTO addRoom(@PathVariable Long id, @Valid @RequestBody RoomTypeRequest request) {
        Property property = getOwnedProperty(id);
        validate(request);
        RoomType room = RoomType.builder().property(property).build();
        applyRoom(room, request);
        room.setIsActive(request.getIsActive() == null || request.getIsActive());
        return PropertyMapper.toRoomDto(roomRepo.save(room), null);
    }

    @PutMapping("/{id}/rooms/{roomId}")
    @Transactional
    public RoomTypeDTO updateRoom(@PathVariable Long id, @PathVariable Long roomId,
                                  @Valid @RequestBody RoomTypeRequest request) {
        RoomType room = getOwnedRoomForUpdate(id, roomId);
        validate(request);
        LocalDate today = ManilaTime.today();
        if (Boolean.FALSE.equals(request.getIsActive())) {
            requireNoFutureBookings(bookingRepo.existsFutureByRoomTypeId(roomId, today));
        }
        if (request.getUnitCount() < room.getUnitCount()
                && availability.maxHeld(room, today, today.plusYears(HORIZON_YEARS)) > request.getUnitCount()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Fewer units than already booked or blocked on a future night");
        }
        applyRoom(room, request);
        if (request.getIsActive() != null) room.setIsActive(request.getIsActive());
        return PropertyMapper.toRoomDto(roomRepo.save(room), null);
    }

    @DeleteMapping("/{id}/rooms/{roomId}")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRoom(@PathVariable Long id, @PathVariable Long roomId) {
        RoomType room = getOwnedRoom(id, roomId);
        requireNoFutureBookings(bookingRepo.existsFutureByRoomTypeId(roomId, ManilaTime.today()));
        if (bookingRepo.existsByRoomTypeId(roomId)) { // keep booking history
            room.setIsActive(false);
            roomRepo.save(room);
        } else {
            roomRepo.delete(room);
        }
    }

    @GetMapping("/{id}/rooms/{roomId}/blocks")
    @Transactional(readOnly = true)
    public List<RoomBlockDTO> blocks(@PathVariable Long id, @PathVariable Long roomId) {
        getOwnedRoom(id, roomId);
        return blockRepo.findByRoomTypeIdOrderByStartDateAsc(roomId).stream().map(PropertyMapper::toBlockDto).toList();
    }

    @PostMapping("/{id}/rooms/{roomId}/blocks")
    @Transactional
    public RoomBlockDTO createBlock(@PathVariable Long id, @PathVariable Long roomId,
                                    @Valid @RequestBody RoomBlockRequest request) {
        RoomType room = getOwnedRoomForUpdate(id, roomId);
        if (!request.getStartDate().isBefore(request.getEndDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startDate must be before endDate");
        }
        LocalDate from = request.getStartDate().isBefore(ManilaTime.today()) ? ManilaTime.today() : request.getStartDate();
        // Only future nights matter: a block entirely in the past holds nothing.
        if (from.isBefore(request.getEndDate())
                && availability.maxHeld(room, from, request.getEndDate()) + request.getUnits() > room.getUnitCount()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough free units to block on those nights");
        }
        return PropertyMapper.toBlockDto(blockRepo.save(RoomBlock.builder().roomType(room)
                .startDate(request.getStartDate()).endDate(request.getEndDate())
                .units(request.getUnits()).note(request.getNote()).build()));
    }

    @DeleteMapping("/{id}/rooms/{roomId}/blocks/{blockId}")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBlock(@PathVariable Long id, @PathVariable Long roomId, @PathVariable Long blockId) {
        getOwnedRoom(id, roomId);
        RoomBlock block = blockRepo.findById(blockId)
                .filter(k -> k.getRoomType().getId().equals(roomId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        blockRepo.delete(block);
    }

    @GetMapping("/{id}/bookings")
    @Transactional(readOnly = true)
    public List<PropertyBookingDTO> bookings(@PathVariable Long id, @RequestParam(required = false) StayStatus status) {
        getOwnedProperty(id);
        return bookingRepo.findByPropertyIdOrderByCheckInDesc(id).stream()
                .filter(b -> status == null || b.getStatus() == status)
                .map(PropertyMapper::toBookingDto).toList();
    }

    private PropertyDTO toDto(Property p) {
        return PropertyMapper.toDto(p, roomRepo.findByPropertyIdOrderByIdAsc(p.getId()));
    }

    private Property getOwnedProperty(Long id) {
        Property property = propertyRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!property.getOwner().getId().equals(currentUser.requireNonAdmin().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner can manage this property");
        }
        return property;
    }

    private RoomType getOwnedRoom(Long id, Long roomId) {
        getOwnedProperty(id);
        return roomRepo.findById(roomId)
                .filter(r -> r.getProperty().getId().equals(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** Lock first so room state read afterwards is fresh, then check owner and membership on the locked entity. */
    private RoomType getOwnedRoomForUpdate(Long id, Long roomId) {
        RoomType room = roomRepo.findByIdForUpdate(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        getOwnedProperty(id);
        if (!room.getProperty().getId().equals(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return room;
    }

    private static void requireNoFutureBookings(boolean hasFuture) {
        if (hasFuture) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "There are upcoming bookings; cancel them first");
        }
    }

    private static void validate(CreatePropertyRequest r) {
        GeoUtil.requireValidPin(r.getLat(), r.getLng(), false);
        UploadUrl.requireUploadUrl(r.getThumbnailImage(), false);
        if (r.getPhotos() != null) r.getPhotos().forEach(u -> UploadUrl.requireUploadUrl(u, false));
    }

    private static void validate(RoomTypeRequest r) {
        if (r.getPhotos() != null) r.getPhotos().forEach(u -> UploadUrl.requireUploadUrl(u, false));
    }

    private static void apply(Property p, CreatePropertyRequest r) {
        if (r.getLat() != null) { // omitted pin keeps the existing one
            p.setLat(r.getLat());
            p.setLng(r.getLng());
        }
        p.setName(r.getName().trim());
        p.setType(r.getType());
        p.setDescription(r.getDescription());
        p.setThumbnailImage(r.getThumbnailImage());
        p.setPhotos(r.getPhotos() == null ? new ArrayList<>() : new ArrayList<>(r.getPhotos()));
        p.setBarangay(r.getBarangay().trim());
        p.setCity(r.getCity().trim());
        p.setCheckInTime(r.getCheckInTime());
        p.setCheckOutTime(r.getCheckOutTime());
        p.setUpdatedAt(ManilaTime.now());
    }

    private static void applyRoom(RoomType room, RoomTypeRequest r) {
        room.setName(r.getName().trim());
        room.setDescription(r.getDescription());
        room.setPhotos(r.getPhotos() == null ? new ArrayList<>() : new ArrayList<>(r.getPhotos()));
        room.setPricePerNight(r.getPricePerNight());
        room.setMaxGuests(r.getMaxGuests());
        room.setUnitCount(r.getUnitCount());
    }
}
