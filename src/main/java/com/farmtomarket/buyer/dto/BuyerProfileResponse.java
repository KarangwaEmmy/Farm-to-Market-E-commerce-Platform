package com.farmtomarket.buyer.dto;

import com.farmtomarket.common.enums.BuyerType;

public record BuyerProfileResponse(
        String id,
        String businessName,
        String buyerType,
        String tinNumber,
        String email,
        String fullName
) {
}
