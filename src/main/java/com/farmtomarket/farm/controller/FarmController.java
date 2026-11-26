package com.farmtomarket.farm.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.farm.dto.FarmCropRequest;
import com.farmtomarket.farm.dto.FarmCropResponse;
import com.farmtomarket.farm.dto.FarmRequest;
import com.farmtomarket.farm.dto.FarmResponse;
import com.farmtomarket.farm.service.FarmService;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Farms", description = "Farm management and crop plans")
@RestController
@RequestMapping("/api/v1/farms")
@RequiredArgsConstructor
public class FarmController {

    private final FarmService farmService;
    private final CurrentUser currentUser;

    @Operation(summary = "List the authenticated farmer's farms")
    @GetMapping("/mine")
    @PreAuthorize("hasAuthority('FARM_MANAGE')")
    public ApiResponse<List<FarmResponse>> mine() {
        return ApiResponse.ok("Farms retrieved successfully", farmService.listMine(currentUser.id()));
    }

    @Operation(summary = "Register a farm")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FARM_MANAGE')")
    public ApiResponse<FarmResponse> create(@Valid @RequestBody FarmRequest request) {
        return ApiResponse.created("Farm created successfully", farmService.create(currentUser.id(), request));
    }

    @Operation(summary = "Get a farm (owner or administrator)")
    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<FarmResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok("Farm retrieved successfully",
                farmService.get(currentUser.id(), currentUser.isAdmin(), id));
    }

    @Operation(summary = "Update a farm (owner or administrator)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FARM_MANAGE') or hasRole('ADMIN')")
    public ApiResponse<FarmResponse> update(@PathVariable UUID id, @Valid @RequestBody FarmRequest request) {
        return ApiResponse.ok("Farm updated successfully",
                farmService.update(currentUser.id(), currentUser.isAdmin(), id, request));
    }

    @Operation(summary = "Delete a farm without listings (owner)")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FARM_MANAGE')")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        farmService.delete(currentUser.id(), id);
        return ApiResponse.success("Farm deleted successfully");
    }

    @Operation(summary = "List crops planted on a farm (owner)")
    @GetMapping("/{id}/crops")
    @PreAuthorize("hasAuthority('FARM_MANAGE')")
    public ApiResponse<List<FarmCropResponse>> listCrops(@PathVariable UUID id) {
        return ApiResponse.ok("Farm crops retrieved successfully", farmService.listCrops(currentUser.id(), id));
    }

    @Operation(summary = "Add a crop plan to a farm (owner)")
    @PostMapping("/{id}/crops")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FARM_MANAGE')")
    public ApiResponse<FarmCropResponse> addCrop(@PathVariable UUID id,
                                                 @Valid @RequestBody FarmCropRequest request) {
        return ApiResponse.created("Farm crop added successfully",
                farmService.addCrop(currentUser.id(), id, request));
    }

    @Operation(summary = "Update a crop plan on a farm (owner)")
    @PutMapping("/{id}/crops/{cropId}")
    @PreAuthorize("hasAuthority('FARM_MANAGE')")
    public ApiResponse<FarmCropResponse> updateCrop(@PathVariable UUID id,
                                                    @PathVariable UUID cropId,
                                                    @Valid @RequestBody FarmCropRequest request) {
        return ApiResponse.ok("Farm crop updated successfully",
                farmService.updateCrop(currentUser.id(), id, cropId, request));
    }

    @Operation(summary = "Remove a crop plan from a farm (owner)")
    @DeleteMapping("/{id}/crops/{cropId}")
    @PreAuthorize("hasAuthority('FARM_MANAGE')")
    public ApiResponse<Void> deleteCrop(@PathVariable UUID id, @PathVariable UUID cropId) {
        farmService.deleteCrop(currentUser.id(), id, cropId);
        return ApiResponse.success("Farm crop removed successfully");
    }
}
