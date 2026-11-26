package com.farmtomarket.cart.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CartResponse(
        UUID id,
        List<CartItemResponse> items,
        int itemCount,
        BigDecimal subtotal,
        String currency,
        boolean allValid
) {
}
