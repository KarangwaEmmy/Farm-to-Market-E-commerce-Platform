package com.farmtomarket.report.controller;

import java.time.LocalDate;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.report.dto.AdminReportResponse;
import com.farmtomarket.report.dto.BuyerReportResponse;
import com.farmtomarket.report.dto.FarmerReportResponse;
import com.farmtomarket.report.dto.SalesReportResponse;
import com.farmtomarket.report.service.ReportService;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Reports", description = "Dashboards and sales reporting")
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final CurrentUser currentUser;

    @Operation(summary = "Platform dashboard (administrator)")
    @GetMapping("/admin/summary")
    @PreAuthorize("hasAuthority('REPORT_ADMIN')")
    public ApiResponse<AdminReportResponse> adminSummary() {
        return ApiResponse.ok("Platform report retrieved successfully", reportService.adminSummary());
    }

    @Operation(summary = "Marketplace sales report (administrator)")
    @GetMapping("/admin/sales")
    @PreAuthorize("hasAuthority('REPORT_ADMIN')")
    public ApiResponse<SalesReportResponse> adminSales(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok("Sales report retrieved successfully", reportService.adminSales(from, to));
    }

    @Operation(summary = "Farmer dashboard")
    @GetMapping("/farmer/summary")
    @PreAuthorize("hasAuthority('REPORT_FARMER')")
    public ApiResponse<FarmerReportResponse> farmerSummary() {
        return ApiResponse.ok("Farmer report retrieved successfully",
                reportService.farmerSummary(currentUser.id()));
    }

    @Operation(summary = "Farmer sales report")
    @GetMapping("/farmer/sales")
    @PreAuthorize("hasAuthority('REPORT_FARMER')")
    public ApiResponse<SalesReportResponse> farmerSales(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok("Farmer sales report retrieved successfully",
                reportService.farmerSales(currentUser.id(), from, to));
    }

    @Operation(summary = "Buyer dashboard")
    @GetMapping("/buyer/summary")
    @PreAuthorize("hasAuthority('REPORT_BUYER')")
    public ApiResponse<BuyerReportResponse> buyerSummary() {
        return ApiResponse.ok("Buyer report retrieved successfully",
                reportService.buyerSummary(currentUser.id()));
    }
}
