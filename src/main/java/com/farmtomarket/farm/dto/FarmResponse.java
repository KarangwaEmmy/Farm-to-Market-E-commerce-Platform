package com.farmtomarket.farm.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FarmResponse(
        UUID id,
        String name,
        String description,
        String addressLine,
        String district,
        String sector,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal sizeHectares,
        String ownershipType,
        UUID farmerId,
        String farmerBusinessName,
        Instant createdAt
) {
}
