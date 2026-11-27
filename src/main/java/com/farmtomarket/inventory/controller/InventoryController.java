package com.farmtomarket.inventory.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.inventory.dto.InventoryResponse;
import com.farmtomarket.inventory.dto.StockAdjustmentRequest;
import com.farmtomarket.inventory.service.InventoryService;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Inventory", description = "Stock levels and adjustments")
@RestController
@RequestMapping("/api/v1/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;
    private final CurrentUser currentUser;

    @Operation(summary = "List the authenticated farmer's stock")
    @GetMapping
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public ApiResponse<List<InventoryResponse>> list() {
        return ApiResponse.ok("Stock retrieved successfully",
                inventoryService.listFarmerInventory(currentUser.id()));
    }

    @Operation(summary = "Get the stock record for a listing")
    @GetMapping("/{listingId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('INVENTORY_MANAGE')")
    public ApiResponse<InventoryResponse> get(@PathVariable UUID listingId) {
        return ApiResponse.ok("Stock record retrieved successfully",
                inventoryService.getForListing(currentUser.id(), currentUser.isAdmin(), listingId));
    }

    @Operation(summary = "Register a harvest or manual stock adjustment")
    @PostMapping("/adjustments")
    @PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
    public ApiResponse<InventoryResponse> adjust(@Valid @RequestBody StockAdjustmentRequest request) {
        return ApiResponse.ok("Stock adjusted successfully", inventoryService.adjust(currentUser.id(), request));
    }
}
