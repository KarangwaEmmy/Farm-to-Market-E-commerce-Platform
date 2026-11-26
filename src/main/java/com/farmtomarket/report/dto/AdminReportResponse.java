package com.farmtomarket.report.dto;

import java.math.BigDecimal;

public record AdminReportResponse(
        long totalUsers,
        long farmers,
        long buyers,
        long pendingFarmerApprovals,
        long activeListings,
        long pendingListings,
        long totalOrders,
        long openOrders,
        BigDecimal grossMerchandiseValue,
        BigDecimal platformCommission,
        long lowStockListings
) {
}
