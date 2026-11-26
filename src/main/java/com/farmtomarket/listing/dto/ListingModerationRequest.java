package com.farmtomarket.listing.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ListingModerationRequest(
        @NotNull Boolean approved,
        @Size(max = 255) String note
) {
}
