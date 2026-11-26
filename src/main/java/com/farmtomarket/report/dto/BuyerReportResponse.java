package com.farmtomarket.report.dto;

import java.math.BigDecimal;

public record BuyerReportResponse(
        long totalOrders,
        long openOrders,
        BigDecimal lifetimeSpend
) {
}
