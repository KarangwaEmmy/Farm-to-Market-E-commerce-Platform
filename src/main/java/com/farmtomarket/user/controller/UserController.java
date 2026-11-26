package com.farmtomarket.user.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
import com.farmtomarket.user.dto.UserStatusRequest;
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

    @Operation(summary = "Get the authenticated user's profile")
    @GetMapping("/me")
    public ApiResponse<UserResponse> me() {
        return ApiResponse.ok("Profile retrieved successfully",
                userService.get(currentUser.id(), true, currentUser.entity().getPublicId()));
    }

    @Operation(summary = "Update the authenticated user's profile")
    @PutMapping("/me")
    public ApiResponse<UserResponse> updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok("Profile updated successfully",
                userService.update(currentUser.id(), false, currentUser.entity().getPublicId(), request));
    }

    @Operation(summary = "Get a user by public id (self or administrator)")
    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<UserResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok("User retrieved successfully",
                userService.get(currentUser.id(), currentUser.isAdmin(), id));
    }

    @Operation(summary = "Update a user (self or administrator)")
    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<UserResponse> update(@PathVariable UUID id,
                                            @Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok("User updated successfully",
                userService.update(currentUser.id(), currentUser.isAdmin(), id, request));
    }

    @Operation(summary = "Activate or suspend a user (administrator)")
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public ApiResponse<UserResponse> updateStatus(@PathVariable UUID id,
                                                  @Valid @RequestBody UserStatusRequest request) {
        return ApiResponse.ok("User status updated successfully",
                userService.updateStatus(currentUser.id(), id, request));
    }

    @Operation(summary = "List roles granted to a user (self or administrator)")
    @GetMapping("/{id}/roles")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<String>> roles(@PathVariable UUID id) {
        return ApiResponse.ok("Roles retrieved successfully",
                userService.roles(currentUser.id(), currentUser.isAdmin(), id));
    }
}
