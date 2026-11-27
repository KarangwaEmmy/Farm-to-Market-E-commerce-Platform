package com.farmtomarket.user.controller;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.enums.UserStatus;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.security.CurrentUser;
import com.farmtomarket.user.dto.UpdateProfileRequest;
import com.farmtomarket.user.dto.UserResponse;
import com.farmtomarket.user.service.UserService;

@Tag(name = "Users", description = "User administration and profile management")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final CurrentUser currentUser;

    @Operation(summary = "List and search users (administrator)")
    @GetMapping
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public ApiResponse<PageResponse<UserResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Users retrieved successfully", userService.search(q, status, role, page, size));
    }

    @Operation(summary = "Update the authenticated user's profile")
    @PutMapping("/me")
    public ApiResponse<UserResponse> updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok("Profile updated successfully",
                userService.update(currentUser.id(), false, currentUser.entity().getPublicId(), request));
    }
}
