package com.farmtomarket.order.controller;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.enums.SupplierOrderStatus;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.order.dto.FarmerOrderResponse;
import com.farmtomarket.order.dto.RejectOrderRequest;
import com.farmtomarket.order.dto.ShipOrderRequest;
import com.farmtomarket.order.dto.SupplierOrderActionRequest;
import com.farmtomarket.order.dto.SupplierOrderListItemResponse;
import com.farmtomarket.order.service.OrderService;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Farmer Orders", description = "Supplier order fulfilment workflow")
@RestController
@RequestMapping("/api/v1/farmer/orders")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('FARMER_ORDER_MANAGE')")
public class FarmerOrderController {

    private final OrderService orderService;
    private final CurrentUser currentUser;

    @Operation(summary = "List supplier orders assigned to the authenticated farmer")
    @GetMapping
    public ApiResponse<PageResponse<SupplierOrderListItemResponse>> list(
            @RequestParam(required = false) SupplierOrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Supplier orders retrieved successfully",
                orderService.farmerOrders(currentUser.id(), status, page, size));
    }

    @Operation(summary = "Get a supplier order with buyer contact and delivery details")
    @GetMapping("/{id}")
    public ApiResponse<FarmerOrderResponse> detail(@PathVariable UUID id) {
        return ApiResponse.ok("Supplier order retrieved successfully",
                orderService.farmerOrderDetail(currentUser.id(), currentUser.isAdmin(), id));
    }

    @Operation(summary = "Confirm a pending supplier order")
    @PostMapping("/{id}/confirm")
    public ApiResponse<FarmerOrderResponse> confirm(@PathVariable UUID id,
                                                    @Valid @RequestBody(required = false)
                                                    SupplierOrderActionRequest request) {
        String note = request == null ? null : request.note();
        return ApiResponse.ok("Supplier order confirmed successfully",
                orderService.confirm(currentUser.id(), id, note));
    }

    @Operation(summary = "Move a confirmed supplier order into preparation")
    @PostMapping("/{id}/prepare")
    public ApiResponse<FarmerOrderResponse> prepare(@PathVariable UUID id,
                                                    @Valid @RequestBody(required = false)
                                                    SupplierOrderActionRequest request) {
        String note = request == null ? null : request.note();
        return ApiResponse.ok("Supplier order is being prepared",
                orderService.prepare(currentUser.id(), id, note));
    }

    @Operation(summary = "Reject a supplier order, releasing reserved stock")
    @PostMapping("/{id}/reject")
    public ApiResponse<FarmerOrderResponse> reject(@PathVariable UUID id,
                                                   @Valid @RequestBody RejectOrderRequest request) {
        return ApiResponse.ok("Supplier order rejected",
                orderService.reject(currentUser.id(), id, request.reason()));
    }

    @Operation(summary = "Ship a supplier order and register logistics tracking")
    @PostMapping("/{id}/ship")
    public ApiResponse<FarmerOrderResponse> ship(@PathVariable UUID id,
                                                 @Valid @RequestBody ShipOrderRequest request) {
        return ApiResponse.ok("Supplier order shipped successfully",
                orderService.ship(currentUser.id(), id, request));
    }

    @Operation(summary = "Mark a shipped supplier order as delivered")
    @PostMapping("/{id}/deliver")
    public ApiResponse<FarmerOrderResponse> deliver(@PathVariable UUID id) {
        return ApiResponse.ok("Supplier order delivered successfully",
                orderService.deliver(currentUser.id(), id));
    }
}
