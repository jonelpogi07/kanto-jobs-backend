package com.kanto_jobs.kanto_jobs.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JobPostTricycleDefaultsTest {
    @Test
    void newJobPostHasNoTricycleFields() {
        JobPost j = JobPost.builder().title("x").build();
        assertNull(j.getTricycleMode());
        assertNull(j.getDispatchStage());
        assertTrue(j.getAttemptedTodaIds().isEmpty());
    }

    @Test
    void systemSettingsTricycleDefaults() {
        SystemSettings s = SystemSettings.builder().build();
        assertEquals(true, s.getTricycleEnabled());
        assertEquals(10, s.getTricycleScreeningUnlockCost());
        assertEquals(2, s.getTricycleDispatchMinutes());
        assertEquals(10.0, s.getTricycleMaxRadiusKm());
    }
}
