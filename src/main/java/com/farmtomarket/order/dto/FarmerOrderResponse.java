package com.farmtomarket.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.farmtomarket.shipment.dto.ShipmentResponse;

public record FarmerOrderResponse(
        UUID id,
        String supplierOrderNumber,
        String orderNumber,
        String status,
        BigDecimal subtotal,
        String rejectionReason,
        String buyerName,
        String buyerBusinessName,
        String buyerPhone,
        String deliveryRecipient,
        String deliveryPhone,
        String deliveryAddress,
        String deliveryDistrict,
        String notes,
        Instant placedAt,
        List<OrderItemResponse> items,
        ShipmentResponse shipment
) {
}
