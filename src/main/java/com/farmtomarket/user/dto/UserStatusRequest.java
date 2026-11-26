package com.farmtomarket.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.farmtomarket.common.enums.UserStatus;

public record UserStatusRequest(
        @NotNull UserStatus status,
        @Size(max = 255) String reason
) {
}
