package com.farmtomarket.cart.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record UpdateCartItemRequest(
        @NotNull @DecimalMin("0.001") BigDecimal quantity
) {
}
