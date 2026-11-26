package com.farmtomarket.inventory.controller;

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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.inventory.dto.InventoryMovementResponse;
import com.farmtomarket.inventory.dto.InventoryResponse;
import com.farmtomarket.inventory.dto.LowStockThresholdRequest;
import com.farmtomarket.inventory.dto.StockAdjustmentRequest;
import com.farmtomarket.inventory.service.InventoryService;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Inventory", description = "Stock levels, adjustments and movement history")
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

    @Operation(summary = "List low stock listings (farmer scope, or all for administrators)")
    @GetMapping("/low-stock")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('INVENTORY_MANAGE')")
    public ApiResponse<List<InventoryResponse>> lowStock() {
        return ApiResponse.ok("Low stock listings retrieved successfully",
                inventoryService.lowStock(currentUser.id(), currentUser.isAdmin()));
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

    @Operation(summary = "Update the low stock threshold of a listing")
    @PatchMapping("/{listingId}/threshold")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('INVENTORY_MANAGE')")
    public ApiResponse<InventoryResponse> updateThreshold(@PathVariable UUID listingId,
                                                          @Valid @RequestBody LowStockThresholdRequest request) {
        return ApiResponse.ok("Low stock threshold updated successfully",
                inventoryService.updateThreshold(currentUser.id(), currentUser.isAdmin(), listingId, request));
    }

    @Operation(summary = "Browse stock movement history")
    @GetMapping("/movements")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('INVENTORY_MANAGE')")
    public ApiResponse<PageResponse<InventoryMovementResponse>> movements(
            @RequestParam(required = false) UUID listingId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Stock movements retrieved successfully",
                inventoryService.movements(currentUser.id(), currentUser.isAdmin(), listingId, page, size));
    }
}
