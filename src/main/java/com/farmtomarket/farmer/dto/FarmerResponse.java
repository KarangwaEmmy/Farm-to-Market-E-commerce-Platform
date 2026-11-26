package com.farmtomarket.farmer.dto;

import java.time.Instant;
import java.util.UUID;

public record FarmerResponse(
        UUID id,
        UUID userId,
        String businessName,
        String nationalId,
        String bio,
        String district,
        String verificationStatus,
        String rejectionReason,
        Instant approvedAt,
        String email,
        String fullName,
        Instant createdAt
) {
}
