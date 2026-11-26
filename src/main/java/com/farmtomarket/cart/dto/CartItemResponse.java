package com.farmtomarket.cart.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record CartItemResponse(
        UUID id,
        UUID listingId,
        String title,
        String productName,
        String farmName,
        String farmerName,
        UUID farmerId,
        String unitCode,
        BigDecimal quantity,
        BigDecimal minOrderQuantity,
        BigDecimal maxOrderQuantity,
        BigDecimal availableQuantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        boolean valid,
        String note
) {
}
