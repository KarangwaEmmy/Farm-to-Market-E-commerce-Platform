package com.farmtomarket.listing.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ListingDetailResponse(
        UUID id,
        String title,
        String description,
        String productName,
        UUID productId,
        String categoryName,
        String farmerName,
        UUID farmerId,
        String farmName,
        String farmDistrict,
        String farmSector,
        BigDecimal farmLatitude,
        BigDecimal farmLongitude,
        String unitCode,
        BigDecimal basePrice,
        String currency,
        BigDecimal minOrderQuantity,
        BigDecimal maxOrderQuantity,
        BigDecimal availableQuantity,
        LocalDate harvestDate,
        LocalDate expiryDate,
        String imageUrl,
        boolean organic,
        String grade,
        boolean featured,
        BigDecimal soldQuantity,
        String status,
        Instant publishedAt,
        List<PriceTierResponse> priceTiers
) {
}
