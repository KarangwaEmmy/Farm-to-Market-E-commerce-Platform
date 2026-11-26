package com.farmtomarket.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.farmtomarket.common.enums.MovementType;

public record StockAdjustmentRequest(
        @NotNull UUID listingId,
        @NotNull BigDecimal quantityDelta,
        @NotNull MovementType type,
        @Size(max = 255) String note
) {
}
