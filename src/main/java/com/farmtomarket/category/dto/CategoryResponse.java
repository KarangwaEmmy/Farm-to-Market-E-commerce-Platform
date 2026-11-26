package com.farmtomarket.category.dto;

import java.util.List;
import java.util.UUID;

public record CategoryResponse(
        UUID id,
        String name,
        String description,
        boolean active,
        UUID parentId,
        List<CategoryResponse> children
) {
}
