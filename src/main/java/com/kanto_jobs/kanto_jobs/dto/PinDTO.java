package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PinDTO {
    private Double lat;
    private Double lng;
    @Size(max = 255) private String label;
}
