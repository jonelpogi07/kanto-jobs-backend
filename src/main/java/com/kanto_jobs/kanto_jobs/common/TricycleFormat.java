package com.kanto_jobs.kanto_jobs.common;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.regex.Pattern;

public final class TricycleFormat {
    private static final Pattern PLATE = Pattern.compile("^[A-Z0-9]{4,8}$");
    private static final Pattern BODY_NUMBER = Pattern.compile("^[A-Z0-9-]{1,12}$");
    private static final Pattern LICENSE_NUMBER = Pattern.compile("^[A-Z0-9-]{5,20}$");

    private TricycleFormat() {
    }

    public static String normalizePlate(String raw) {
        return normalize(raw, PLATE, "Invalid plate number", true);
    }

    public static String normalizeBodyNumber(String raw) {
        return normalize(raw, BODY_NUMBER, "Invalid body number", false);
    }

    public static String normalizeLicenseNumber(String raw) {
        return normalize(raw, LICENSE_NUMBER, "Invalid license number", false);
    }

    private static String normalize(String raw, Pattern pattern, String message, boolean stripSpacesAndDashes) {
        if (raw == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        String value = raw.trim().toUpperCase();
        if (stripSpacesAndDashes) {
            value = value.replaceAll("[\\s-]", "");
        }
        if (!pattern.matcher(value).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return value;
    }
}
