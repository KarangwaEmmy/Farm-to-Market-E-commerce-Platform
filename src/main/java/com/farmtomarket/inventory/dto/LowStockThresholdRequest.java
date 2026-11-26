package com.farmtomarket.inventory.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record LowStockThresholdRequest(
        @NotNull @DecimalMin("0.0") BigDecimal lowStockThreshold
) {
}
