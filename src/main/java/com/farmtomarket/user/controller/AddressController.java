package com.farmtomarket.user.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.security.CurrentUser;
import com.farmtomarket.user.dto.AddressRequest;
import com.farmtomarket.user.dto.AddressResponse;
import com.farmtomarket.user.service.AddressService;

@Tag(name = "Buyer Addresses", description = "Delivery addresses owned by the authenticated buyer")
@RestController
@RequestMapping("/api/v1/addresses")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADDRESS_MANAGE')")
public class AddressController {

    private final AddressService addressService;
    private final CurrentUser currentUser;

    @Operation(summary = "List the buyer's delivery addresses")
    @GetMapping
    public ApiResponse<List<AddressResponse>> list() {
        return ApiResponse.ok("Addresses retrieved successfully", addressService.list(currentUser.id()));
    }

    @Operation(summary = "Create a delivery address")
    @PostMapping
    public ResponseEntity<ApiResponse<AddressResponse>> create(@Valid @RequestBody AddressRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Address created successfully",
                        addressService.create(currentUser.id(), request)));
    }

    @Operation(summary = "Update a delivery address")
    @PutMapping("/{id}")
    public ApiResponse<AddressResponse> update(@PathVariable UUID id,
                                               @Valid @RequestBody AddressRequest request) {
        return ApiResponse.ok("Address updated successfully",
                addressService.update(currentUser.id(), id, request));
    }

    @Operation(summary = "Mark an address as the default delivery address")
    @PatchMapping("/{id}/default")
    public ApiResponse<AddressResponse> setDefault(@PathVariable UUID id) {
        return ApiResponse.ok("Default address updated successfully",
                addressService.setDefault(currentUser.id(), id));
    }

    @Operation(summary = "Delete a delivery address")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        addressService.delete(currentUser.id(), id);
        return ApiResponse.success("Address deleted successfully");
    }
}
