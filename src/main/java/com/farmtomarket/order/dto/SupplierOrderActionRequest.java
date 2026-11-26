package com.farmtomarket.order.dto;

import jakarta.validation.constraints.Size;

public record SupplierOrderActionRequest(
        @Size(max = 255) String note
) {
}
