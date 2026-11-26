package com.farmtomarket.product.dto;

import java.time.Instant;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String name,
        String description,
        UUID categoryId,
        String categoryName,
        Long defaultUnitId,
        String unitCode,
        String unitLabel,
        Long gradeId,
        String gradeCode,
        String gradeLabel,
        boolean organic,
        boolean active,
        Instant createdAt
) {
}
