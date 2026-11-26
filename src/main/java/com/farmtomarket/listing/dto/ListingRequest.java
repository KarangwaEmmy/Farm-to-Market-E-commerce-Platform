package com.farmtomarket.listing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Create or update a farmer product listing")
public record ListingRequest(
        @NotNull UUID productId,
        @NotNull UUID farmId,
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String description,
        @Schema(example = "https://images.example.com/tomatoes.jpg")
        @Size(max = 500) String imageUrl,
        @NotNull Long unitId,
        @DecimalMin(value = "0.001") BigDecimal minOrderQuantity,
        @DecimalMin(value = "0.001") BigDecimal maxOrderQuantity,
        @NotNull @DecimalMin(value = "0.01") BigDecimal basePrice,
        LocalDate harvestDate,
        LocalDate expiryDate,
        @Schema(description = "Initial stock registered as a harvest movement (create only)")
        @DecimalMin(value = "0.0") BigDecimal initialQuantity,
        @DecimalMin(value = "0.0") BigDecimal lowStockThreshold,
        @Valid List<PriceTierRequest> priceTiers
) {
}
