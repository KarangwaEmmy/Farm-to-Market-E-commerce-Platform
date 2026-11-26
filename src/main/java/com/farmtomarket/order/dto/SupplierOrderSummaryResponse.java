package com.farmtomarket.order.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SupplierOrderSummaryResponse(
        UUID id,
        String supplierOrderNumber,
        UUID farmerId,
        String farmerName,
        String status,
        BigDecimal subtotal,
        String rejectionReason,
        String trackingNumber,
        String shipmentStatus,
        List<OrderItemResponse> items
) {
}
