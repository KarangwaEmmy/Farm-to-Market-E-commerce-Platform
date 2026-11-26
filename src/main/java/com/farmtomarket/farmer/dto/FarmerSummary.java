package com.farmtomarket.farmer.dto;

import java.util.UUID;

public record FarmerSummary(
        UUID id,
        String businessName,
        String district,
        String bio,
        String verificationStatus
) {
}
