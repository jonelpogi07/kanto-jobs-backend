package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.Toda;
import com.kanto_jobs.kanto_jobs.domain.TodaStatus;
import com.kanto_jobs.kanto_jobs.domain.TricycleDriver;

/** The president's own view of their TODA (includes document URLs). */
public record TodaDTO(Long id, String name, String barangay, String city, Double lat, Double lng,
                      String ltfrbPermitNumber, String ltfrbPermitUrl, TodaStatus status, String rejectionReason,
                      String presidentName, TricycleDriverDTO presidentDriver) {
    public static TodaDTO from(Toda t, TricycleDriver presidentDriver) {
        TricycleDriverDTO pd = presidentDriver == null ? null : TricycleDriverDTO.from(presidentDriver);
        return new TodaDTO(t.getId(), t.getName(), t.getBarangay(), t.getCity(), t.getLat(), t.getLng(),
                t.getLtfrbPermitNumber(), t.getLtfrbPermitUrl(), t.getStatus(), t.getRejectionReason(),
                pd == null ? null : pd.userName(), pd);
    }
}
