package com.farmtomarket.cart.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.cart.dto.AddCartItemRequest;
import com.farmtomarket.cart.dto.CartResponse;
import com.farmtomarket.cart.dto.UpdateCartItemRequest;
import com.farmtomarket.cart.service.CartService;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Cart", description = "Buyer shopping cart")
@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('CART_MANAGE')")
public class CartController {

    private final CartService cartService;
    private final CurrentUser currentUser;

    @Operation(summary = "Get the authenticated buyer's cart with live prices and availability")
    @GetMapping
    public ApiResponse<CartResponse> get() {
        return ApiResponse.ok("Cart retrieved successfully", cartService.getCart(currentUser.id()));
    }

    @Operation(summary = "Add a listing to the cart")
    @PostMapping("/items")
    public ApiResponse<CartResponse> add(@Valid @RequestBody AddCartItemRequest request) {
        return ApiResponse.ok("Item added to cart successfully", cartService.addItem(currentUser.id(), request));
    }

    @Operation(summary = "Update the quantity of a cart item")
    @PutMapping("/items/{itemId}")
    public ApiResponse<CartResponse> update(@PathVariable UUID itemId,
                                            @Valid @RequestBody UpdateCartItemRequest request) {
        return ApiResponse.ok("Cart item updated successfully",
                cartService.updateItem(currentUser.id(), itemId, request));
    }

    @Operation(summary = "Remove an item from the cart")
    @DeleteMapping("/items/{itemId}")
    public ApiResponse<CartResponse> remove(@PathVariable UUID itemId) {
        return ApiResponse.ok("Cart item removed successfully", cartService.removeItem(currentUser.id(), itemId));
    }

    @Operation(summary = "Empty the cart")
    @DeleteMapping
    public ApiResponse<CartResponse> clear() {
        return ApiResponse.ok("Cart cleared successfully", cartService.clear(currentUser.id()));
    }
}
