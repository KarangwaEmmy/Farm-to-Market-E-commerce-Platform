package com.farmtomarket.listing.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PriceHistoryResponse(
        BigDecimal unitPrice,
        Instant effectiveFrom,
        String createdBy
) {
}
