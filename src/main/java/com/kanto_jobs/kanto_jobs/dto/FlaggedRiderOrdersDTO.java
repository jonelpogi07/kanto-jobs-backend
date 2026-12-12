package com.kanto_jobs.kanto_jobs.dto;

import java.util.List;

public record FlaggedRiderOrdersDTO(List<MerchantOrderDTO> delivery, List<PabiliOrderDTO> pabili) {}
