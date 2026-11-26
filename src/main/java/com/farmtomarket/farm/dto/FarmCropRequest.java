package com.farmtomarket.farm.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import com.farmtomarket.common.enums.FarmCropStatus;

public record FarmCropRequest(
        @NotNull UUID cropId,
        UUID varietyId,
        @DecimalMin("0.01") BigDecimal plantedAreaHectares,
        LocalDate plantingDate,
        LocalDate expectedHarvestDate,
        FarmCropStatus status,
        String notes
) {
}
