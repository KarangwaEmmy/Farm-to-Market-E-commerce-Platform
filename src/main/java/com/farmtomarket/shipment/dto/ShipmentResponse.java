package com.farmtomarket.shipment.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ShipmentResponse(
        UUID id,
        String trackingNumber,
        UUID supplierOrderId,
        String orderNumber,
        String status,
        String logisticsProvider,
        String driverName,
        String driverPhone,
        String pickupAddress,
        String deliveryAddress,
        LocalDate estimatedDeliveryDate,
        Instant deliveredAt,
        List<TrackingEventResponse> events
) {
}
