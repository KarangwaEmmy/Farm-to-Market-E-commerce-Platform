package com.farmtomarket.product.controller;

import java.util.List;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.farm.dto.CropResponse;
import com.farmtomarket.product.dto.CurrencyResponse;
import com.farmtomarket.product.dto.MeasurementUnitResponse;
import com.farmtomarket.product.dto.ProductGradeResponse;
import com.farmtomarket.product.service.ReferenceService;

@Tag(name = "Reference data", description = "Units, grades, currencies and crops")
@RestController
@RequestMapping("/api/v1/reference")
@RequiredArgsConstructor
public class ReferenceController {

    private final ReferenceService referenceService;

    @Operation(summary = "List active measurement units")
    @GetMapping("/units")
    public ApiResponse<List<MeasurementUnitResponse>> units() {
        return ApiResponse.ok("Measurement units retrieved successfully", referenceService.units());
    }

    @Operation(summary = "List product grades")
    @GetMapping("/grades")
    public ApiResponse<List<ProductGradeResponse>> grades() {
        return ApiResponse.ok("Product grades retrieved successfully", referenceService.grades());
    }

    @Operation(summary = "List currencies")
    @GetMapping("/currencies")
    public ApiResponse<List<CurrencyResponse>> currencies() {
        return ApiResponse.ok("Currencies retrieved successfully", referenceService.currencies());
    }

    @Operation(summary = "List supported crops and varieties")
    @GetMapping("/crops")
    public ApiResponse<List<CropResponse>> crops() {
        return ApiResponse.ok("Crops retrieved successfully", referenceService.crops());
    }
}
