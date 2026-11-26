package com.farmtomarket.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InventoryMovementResponse(
        Long id,
        UUID listingId,
        String listingTitle,
        String movementType,
        BigDecimal quantityDelta,
        String referenceType,
        Long referenceId,
        String note,
        String createdBy,
        Instant createdAt
) {
}
