package com.farmtomarket.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

import com.farmtomarket.common.enums.BuyerType;
import com.farmtomarket.common.enums.RegistrationRole;

@Schema(description = "Account registration payload")
public record RegisterRequest(
        @Schema(example = "buyer@example.com")
        @NotBlank @Email @Size(max = 150) String email,

        @Schema(example = "Secret@123")
        @NotBlank @Size(min = 8, max = 72) String password,

        @NotBlank @Size(max = 80) String firstName,

        @NotBlank @Size(max = 80) String lastName,

        @Size(max = 30) String phone,

        @Schema(description = "BUYER or FARMER. Administrator accounts are provisioned internally.",
                example = "BUYER")
        @NotNull RegistrationRole role,

        @Schema(description = "Farmer business name or buyer business name", example = "Kigali Fresh Kitchen")
        @Size(max = 150) String businessName,

        @Size(max = 80) String district,

        @Schema(description = "National ID (farmers)")
        @Size(max = 40) String nationalId,

        @Schema(description = "Farmer biography or production summary")
        @Size(max = 2000) String bio,

        @Schema(description = "Buyer category (buyers only)")
        BuyerType buyerType
) {
}
