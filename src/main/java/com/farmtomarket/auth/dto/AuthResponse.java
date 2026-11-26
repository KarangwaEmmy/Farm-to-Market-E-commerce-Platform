package com.farmtomarket.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.farmtomarket.user.dto.UserResponse;

public record AuthResponse(
        @Schema(description = "Short-lived JWT access token") String accessToken,
        @Schema(description = "Opaque refresh token, rotated on every refresh") String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UserResponse user
) {
}
