package com.farmtomarket.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.farmtomarket.user.entity.UserAddress;

public record AddressRequest(
        @NotBlank @Size(max = 60) String label,
        @NotBlank @Size(max = 120) String recipientName,
        @NotBlank @Size(max = 30) String phone,
        @NotBlank @Size(max = 200) String line1,
        @Size(max = 200) String line2,
        @NotBlank @Size(max = 80) String district,
        @Size(max = 80) String sector,
        Boolean defaultAddress
) {

    public static AddressResponse toResponse(UserAddress address) {
        return new AddressResponse(
                address.getPublicId().toString(),
                address.getLabel(),
                address.getRecipientName(),
                address.getPhone(),
                address.getLine1(),
                address.getLine2(),
                address.getDistrict(),
                address.getSector(),
                address.isDefaultAddress());
    }
}
