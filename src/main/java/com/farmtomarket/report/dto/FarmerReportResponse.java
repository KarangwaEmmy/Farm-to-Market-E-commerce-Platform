package com.farmtomarket.report.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record FarmerReportResponse(
        UUID farmerId,
        long activeListings,
        long totalListings,
        long totalSupplierOrders,
        long pendingSupplierOrders,
        BigDecimal deliveredSales,
        BigDecimal estimatedCommission,
        BigDecimal stockValue,
        long lowStockListings
) {
}
