package com.farmtomarket.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderDetailResponse(
        UUID id,
        String orderNumber,
        String status,
        BigDecimal subtotal,
        BigDecimal deliveryFee,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String currency,
        String deliveryRecipient,
        String deliveryPhone,
        String deliveryAddress,
        String deliveryDistrict,
        String notes,
        Instant placedAt,
        List<SupplierOrderSummaryResponse> supplierOrders
) {
}
