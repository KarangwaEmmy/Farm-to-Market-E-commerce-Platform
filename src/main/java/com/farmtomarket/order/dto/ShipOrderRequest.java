package com.farmtomarket.order.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShipOrderRequest(
        @NotBlank @Size(max = 150) String logisticsProvider,
        @Size(max = 120) String driverName,
        @Size(max = 30) String driverPhone,
        @Size(max = 255) String pickupAddress,
        LocalDate estimatedDeliveryDate
) {
}
