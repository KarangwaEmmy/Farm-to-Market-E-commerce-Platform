package com.farmtomarket.farmer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateFarmerRequest(
        @NotBlank @Size(max = 150) String businessName,
        @Size(max = 40) String nationalId,
        @Size(max = 2000) String bio,
        @Size(max = 80) String district
) {
}
