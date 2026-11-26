package com.farmtomarket.farmer.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FarmerApprovalRequest(
        @NotNull Boolean approved,
        @Size(max = 255) String reason
) {
}
