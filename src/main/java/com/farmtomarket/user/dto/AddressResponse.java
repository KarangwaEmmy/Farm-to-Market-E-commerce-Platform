package com.farmtomarket.user.dto;

public record AddressResponse(
        String id,
        String label,
        String recipientName,
        String phone,
        String line1,
        String line2,
        String district,
        String sector,
        boolean defaultAddress
) {
}
