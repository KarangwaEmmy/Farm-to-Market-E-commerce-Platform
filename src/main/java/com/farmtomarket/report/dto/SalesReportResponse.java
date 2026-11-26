package com.farmtomarket.report.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SalesReportResponse(
        Instant from,
        Instant to,
        BigDecimal totalSales,
        long orderCount,
        List<SalesPointResponse> points
) {
}
