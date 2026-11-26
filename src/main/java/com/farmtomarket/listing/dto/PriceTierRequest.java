package com.farmtomarket.listing.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record PriceTierRequest(
        @NotNull @DecimalMin("0.001") BigDecimal minQuantity,
        @DecimalMin("0.001") BigDecimal maxQuantity,
        @NotNull @DecimalMin("0.01") BigDecimal unitPrice
) {
}
