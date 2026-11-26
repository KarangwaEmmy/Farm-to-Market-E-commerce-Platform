package com.farmtomarket.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record InventoryResponse(
        UUID id,
        UUID listingId,
        String listingTitle,
        String productName,
        String unitCode,
        String farmerName,
        String listingStatus,
        BigDecimal quantityOnHand,
        BigDecimal quantityReserved,
        BigDecimal availableQuantity,
        BigDecimal lowStockThreshold,
        boolean lowStock
) {
}
