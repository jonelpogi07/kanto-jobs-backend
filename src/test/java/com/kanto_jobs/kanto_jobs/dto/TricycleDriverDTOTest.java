package com.kanto_jobs.kanto_jobs.dto;

import com.kanto_jobs.kanto_jobs.domain.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TricycleDriverDTOTest {
    @Test
    void fromCarriesTodaStatus() {
        TricycleDriver d = TricycleDriver.builder()
                .user(User.builder().id(1L).build())
                .toda(Toda.builder().id(3L).name("T").status(TodaStatus.SUSPENDED).build())
                .build();
        assertEquals(TodaStatus.SUSPENDED, TricycleDriverDTO.from(d).todaStatus());
    }
}
