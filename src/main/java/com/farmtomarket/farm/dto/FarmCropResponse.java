package com.farmtomarket.farm.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record FarmCropResponse(
        UUID id,
        UUID cropId,
        String cropName,
        String varietyName,
        BigDecimal plantedAreaHectares,
        LocalDate plantingDate,
        LocalDate expectedHarvestDate,
        String status,
        String notes
) {
}
