package com.farmtomarket.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginRequest(
        @Schema(example = "buyer@example.com") @NotBlank @Email String email,
        @Schema(example = "Secret@123") @NotBlank String password
) {
}
