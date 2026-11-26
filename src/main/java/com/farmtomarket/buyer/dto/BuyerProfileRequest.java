package com.farmtomarket.buyer.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.farmtomarket.common.enums.BuyerType;

public record BuyerProfileRequest(
        @Size(max = 150) String businessName,
        @NotNull BuyerType buyerType,
        @Size(max = 40) String tinNumber
) {
}
