package com.farmtomarket.order.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CheckoutRequest(
        @NotBlank @Size(max = 120) String deliveryRecipient,
        @NotBlank @Size(max = 30) String deliveryPhone,
        @NotBlank @Size(max = 500) String deliveryAddress,
        @NotBlank @Size(max = 80) String deliveryDistrict,
        @Size(max = 500) String notes,
        UUID idempotencyKey
) {
}
