package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.Toda;

/** Public dropdown entry: no coordinates, no documents. */
public record TodaOptionDTO(Long id, String name, String barangay, String city) {
    public static TodaOptionDTO from(Toda t) {
        return new TodaOptionDTO(t.getId(), t.getName(), t.getBarangay(), t.getCity());
    }
}
