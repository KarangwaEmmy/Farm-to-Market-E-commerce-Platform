package com.farmtomarket.listing.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record PriceQuoteResponse(
        UUID listingId,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal,
        String tierDescription,
        String currency,
        BigDecimal availableQuantity
) {
}
