package com.farmtomarket.farm.dto;

import java.util.List;
import java.util.UUID;

public record CropResponse(
        UUID id,
        String name,
        String description,
        List<CropVarietyResponse> varieties
) {
}
