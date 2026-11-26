package com.farmtomarket.cart.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record AddCartItemRequest(
        @NotNull UUID listingId,
        @NotNull @DecimalMin("0.001") BigDecimal quantity
) {
}
