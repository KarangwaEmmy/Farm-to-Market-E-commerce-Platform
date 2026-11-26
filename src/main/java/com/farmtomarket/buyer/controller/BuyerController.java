package com.farmtomarket.buyer.controller;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.buyer.dto.BuyerProfileRequest;
import com.farmtomarket.buyer.dto.BuyerProfileResponse;
import com.farmtomarket.buyer.service.BuyerService;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Buyer Profile", description = "Buyer business profile")
@RestController
@RequestMapping("/api/v1/buyers")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('BUYER_PROFILE_MANAGE')")
public class BuyerController {

    private final BuyerService buyerService;
    private final CurrentUser currentUser;

    @Operation(summary = "Get the authenticated buyer's profile")
    @GetMapping("/me")
    public ApiResponse<BuyerProfileResponse> me() {
        return ApiResponse.ok("Buyer profile retrieved successfully",
                buyerService.getProfile(currentUser.id()));
    }

    @Operation(summary = "Update the authenticated buyer's profile")
    @PutMapping("/me")
    public ApiResponse<BuyerProfileResponse> update(@Valid @RequestBody BuyerProfileRequest request) {
        return ApiResponse.ok("Buyer profile updated successfully",
                buyerService.updateProfile(currentUser.id(), request));
    }
}
