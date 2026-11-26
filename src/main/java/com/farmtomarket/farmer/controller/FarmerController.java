package com.farmtomarket.farmer.controller;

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

import com.farmtomarket.common.enums.FarmerVerificationStatus;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.farmer.dto.FarmerApprovalRequest;
import com.farmtomarket.farmer.dto.FarmerResponse;
import com.farmtomarket.farmer.dto.FarmerSummary;
import com.farmtomarket.farmer.dto.UpdateFarmerRequest;
import com.farmtomarket.farmer.service.FarmerService;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Farmers", description = "Farmer profiles and verification workflow")
@RestController
@RequestMapping("/api/v1/farmers")
@RequiredArgsConstructor
public class FarmerController {

    private final FarmerService farmerService;
    private final CurrentUser currentUser;

    @Operation(summary = "Get the authenticated farmer's profile")
    @GetMapping("/me")
    @PreAuthorize("hasAuthority('FARMER_PROFILE_MANAGE')")
    public ApiResponse<FarmerResponse> me() {
        return ApiResponse.ok("Farmer profile retrieved successfully", farmerService.me(currentUser.id()));
    }

    @Operation(summary = "Update the authenticated farmer's profile")
    @PutMapping("/me")
    @PreAuthorize("hasAuthority('FARMER_PROFILE_MANAGE')")
    public ApiResponse<FarmerResponse> updateMe(@Valid @RequestBody UpdateFarmerRequest request) {
        return ApiResponse.ok("Farmer profile updated successfully",
                farmerService.updateMe(currentUser.id(), request));
    }

    @Operation(summary = "List farmer profiles by verification status (administrator)")
    @GetMapping
    @PreAuthorize("hasAuthority('FARMER_APPROVE')")
    public ApiResponse<PageResponse<FarmerResponse>> list(
            @RequestParam(required = false) FarmerVerificationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Farmer profiles retrieved successfully", farmerService.list(status, page, size));
    }

    @Operation(summary = "Get a farmer's public profile")
    @GetMapping("/{id}")
    public ApiResponse<FarmerSummary> get(@PathVariable UUID id) {
        return ApiResponse.ok("Farmer retrieved successfully", farmerService.getPublicProfile(id));
    }

    @Operation(summary = "Approve or reject a farmer profile (administrator)")
    @PatchMapping("/{id}/verification")
    @PreAuthorize("hasAuthority('FARMER_APPROVE')")
    public ApiResponse<FarmerResponse> review(@PathVariable UUID id,
                                              @Valid @RequestBody FarmerApprovalRequest request) {
        return ApiResponse.ok("Farmer verification updated successfully",
                farmerService.review(currentUser.id(), id, request.approved(), request.reason()));
    }
}
