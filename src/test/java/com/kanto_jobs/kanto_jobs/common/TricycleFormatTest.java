package com.kanto_jobs.kanto_jobs.common;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TricycleFormatTest {
    @Test
    void plateNormalised() {
        assertEquals("AB1234", TricycleFormat.normalizePlate(" ab-12 34 "));
    }

    @Test
    void plateTooShort() {
        assertThrows(ResponseStatusException.class, () -> TricycleFormat.normalizePlate("A1"));
    }

    @Test
    void bodyNormalised() {
        assertEquals("BT-0123", TricycleFormat.normalizeBodyNumber(" bt-0123 "));
    }

    @Test
    void bodyRejectsSpaces() {
        assertThrows(ResponseStatusException.class, () -> TricycleFormat.normalizeBodyNumber("BT 01"));
    }

    @Test
    void licenseNormalised() {
        assertEquals("N01-23-456789", TricycleFormat.normalizeLicenseNumber("n01-23-456789"));
    }
}
