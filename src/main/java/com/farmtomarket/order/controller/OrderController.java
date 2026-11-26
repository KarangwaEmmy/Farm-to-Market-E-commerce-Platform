package com.farmtomarket.order.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.enums.OrderStatus;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.order.dto.CheckoutRequest;
import com.farmtomarket.order.dto.OrderDetailResponse;
import com.farmtomarket.order.dto.OrderSummaryResponse;
import com.farmtomarket.order.service.OrderService;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Orders", description = "Buyer checkout and multi-seller orders")
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final CurrentUser currentUser;

    @Operation(summary = "Check out the cart, creating one parent order and one order per farmer")
    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ORDER_PLACE')")
    public ApiResponse<OrderDetailResponse> checkout(@Valid @RequestBody CheckoutRequest request) {
        return ApiResponse.created("Order placed successfully", orderService.checkout(currentUser.id(), request));
    }

    @Operation(summary = "List the authenticated buyer's orders")
    @GetMapping
    @PreAuthorize("hasAuthority('ORDER_PLACE')")
    public ApiResponse<PageResponse<OrderSummaryResponse>> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Orders retrieved successfully",
                orderService.buyerOrders(currentUser.id(), status, page, size));
    }

    @Operation(summary = "Get an order with its supplier orders (buyer or administrator)")
    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<OrderDetailResponse> detail(@PathVariable UUID id) {
        return ApiResponse.ok("Order retrieved successfully",
                orderService.buyerOrderDetail(currentUser.id(), currentUser.isAdmin(), id));
    }

    @Operation(summary = "Cancel an order that no farmer has confirmed yet")
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('ORDER_PLACE')")
    public ApiResponse<OrderDetailResponse> cancel(@PathVariable UUID id) {
        return ApiResponse.ok("Order cancelled successfully",
                orderService.cancelBuyerOrder(currentUser.id(), id));
    }
}
