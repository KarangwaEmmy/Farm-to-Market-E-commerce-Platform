package com.farmtomarket.farm.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.farmtomarket.common.enums.OwnershipType;

public record FarmRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 2000) String description,
        @Size(max = 200) String addressLine,
        @NotBlank @Size(max = 80) String district,
        @Size(max = 80) String sector,
        BigDecimal latitude,
        BigDecimal longitude,
        @NotNull @DecimalMin("0.01") BigDecimal sizeHectares,
        @NotNull OwnershipType ownershipType
) {
}
