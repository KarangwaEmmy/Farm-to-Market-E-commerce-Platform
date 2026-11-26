package com.farmtomarket.listing.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ListingSummaryResponse(
        UUID id,
        String title,
        String productName,
        String categoryName,
        String farmName,
        String district,
        String farmerName,
        UUID farmerId,
        BigDecimal basePrice,
        String currency,
        String unitCode,
        BigDecimal availableQuantity,
        BigDecimal minOrderQuantity,
        BigDecimal maxOrderQuantity,
        LocalDate harvestDate,
        String imageUrl,
        boolean organic,
        String grade,
        boolean featured,
        BigDecimal soldQuantity,
        Instant publishedAt
) {
}
