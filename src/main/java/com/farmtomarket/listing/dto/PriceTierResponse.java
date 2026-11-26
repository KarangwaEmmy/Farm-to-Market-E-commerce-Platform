package com.farmtomarket.listing.dto;

import java.math.BigDecimal;

public record PriceTierResponse(
        BigDecimal minQuantity,
        BigDecimal maxQuantity,
        BigDecimal unitPrice
) {
}
