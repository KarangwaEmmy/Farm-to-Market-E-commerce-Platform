package com.farmtomarket.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SupplierOrderListItemResponse(
        UUID id,
        String supplierOrderNumber,
        String orderNumber,
        String buyerName,
        String status,
        BigDecimal subtotal,
        int itemCount,
        Instant placedAt
) {
}
