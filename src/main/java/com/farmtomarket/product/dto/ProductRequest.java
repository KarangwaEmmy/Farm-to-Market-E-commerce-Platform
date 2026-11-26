package com.farmtomarket.product.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 2000) String description,
        @NotNull UUID categoryId,
        @NotNull Long defaultUnitId,
        @NotNull Long gradeId,
        Boolean organic,
        Boolean active
) {
}
