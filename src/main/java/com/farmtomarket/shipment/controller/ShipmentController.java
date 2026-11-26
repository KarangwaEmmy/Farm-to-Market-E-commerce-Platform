package com.farmtomarket.shipment.controller;

import java.util.UUID;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.security.CurrentUser;
import com.farmtomarket.shipment.dto.ShipmentResponse;
import com.farmtomarket.shipment.service.ShipmentService;

@Tag(name = "Shipments", description = "Logistics tracking")
@RestController
@RequestMapping("/api/v1/shipments")
@RequiredArgsConstructor
public class ShipmentController {

    private final ShipmentService shipmentService;
    private final CurrentUser currentUser;

    @Operation(summary = "Track a shipment (buyer, farmer or administrator)")
    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<ShipmentResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok("Shipment retrieved successfully",
                shipmentService.get(currentUser.id(), currentUser.isAdmin(), id));
    }
}
