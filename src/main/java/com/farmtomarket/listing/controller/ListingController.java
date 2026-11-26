package com.farmtomarket.listing.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.enums.ListingStatus;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.listing.dto.ListingDetailResponse;
import com.farmtomarket.listing.dto.ListingModerationRequest;
import com.farmtomarket.listing.dto.ListingRequest;
import com.farmtomarket.listing.dto.ListingSummaryResponse;
import com.farmtomarket.listing.dto.PriceHistoryResponse;
import com.farmtomarket.listing.dto.PriceQuoteResponse;
import com.farmtomarket.listing.service.ListingService;
import com.farmtomarket.security.CurrentUser;
import com.farmtomarket.security.UserPrincipal;

@Tag(name = "Listings", description = "Marketplace listings, tiered pricing and moderation")
@RestController
@RequestMapping("/api/v1/listings")
@RequiredArgsConstructor
public class ListingController {

    private final ListingService listingService;
    private final CurrentUser currentUser;

    @Operation(summary = "Search published marketplace listings")
    @GetMapping({"", "/search"})
    public ApiResponse<PageResponse<ListingSummaryResponse>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID farmerId,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Boolean organic,
            @RequestParam(required = false) Long gradeId,
            @RequestParam(required = false) Boolean featured,
            @RequestParam(required = false) Boolean inStock,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Listings retrieved successfully", listingService.search(q, categoryId, farmerId,
                district, minPrice, maxPrice, organic, gradeId, featured, inStock, sort, page, size));
    }

    @Operation(summary = "List the authenticated farmer's own listings")
    @GetMapping("/mine")
    @PreAuthorize("hasAuthority('LISTING_MANAGE')")
    public ApiResponse<PageResponse<ListingSummaryResponse>> mine(
            @RequestParam(required = false) ListingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Your listings retrieved successfully",
                listingService.mine(currentUser.id(), status, page, size));
    }

    @Operation(summary = "Get listing details (public when approved)")
    @GetMapping("/{id}")
    public ApiResponse<ListingDetailResponse> detail(@PathVariable UUID id) {
        Optional<UserPrincipal> principal = currentUser.optionalPrincipal();
        Long actorId = principal.map(UserPrincipal::getId).orElse(null);
        return ApiResponse.ok("Listing retrieved successfully",
                listingService.detail(actorId, isAdmin(principal), id));
    }

    @Operation(summary = "Quote the unit price and subtotal for a quantity")
    @GetMapping("/{id}/price-quote")
    public ApiResponse<PriceQuoteResponse> priceQuote(@PathVariable UUID id,
                                                      @RequestParam BigDecimal quantity) {
        return ApiResponse.ok("Price quote calculated successfully", listingService.priceQuote(id, quantity));
    }

    @Operation(summary = "View the price change history of a listing (owner or administrator)")
    @GetMapping("/{id}/price-history")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<PriceHistoryResponse>> priceHistory(@PathVariable UUID id) {
        Optional<UserPrincipal> principal = currentUser.optionalPrincipal();
        return ApiResponse.ok("Price history retrieved successfully",
                listingService.priceHistory(currentUser.id(), isAdmin(principal), id));
    }

    @Operation(summary = "Create a listing (farmer)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('LISTING_MANAGE')")
    public ApiResponse<ListingDetailResponse> create(@Valid @RequestBody ListingRequest request) {
        return ApiResponse.created("Listing created and submitted for approval",
                listingService.create(currentUser.id(), request));
    }

    @Operation(summary = "Update a listing (owner)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('LISTING_MANAGE')")
    public ApiResponse<ListingDetailResponse> update(@PathVariable UUID id,
                                                     @Valid @RequestBody ListingRequest request) {
        return ApiResponse.ok("Listing updated successfully", listingService.update(currentUser.id(), id, request));
    }

    @Operation(summary = "Submit a draft or rejected listing for approval")
    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('LISTING_MANAGE')")
    public ApiResponse<ListingDetailResponse> submit(@PathVariable UUID id) {
        return ApiResponse.ok("Listing submitted for approval", listingService.submit(currentUser.id(), id));
    }

    @Operation(summary = "Delete a draft or rejected listing without orders (owner)")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('LISTING_MANAGE')")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        listingService.delete(currentUser.id(), id);
        return ApiResponse.success("Listing deleted successfully");
    }

    @Operation(summary = "Approve or reject a listing (administrator)")
    @PatchMapping("/{id}/moderation")
    @PreAuthorize("hasAuthority('LISTING_MODERATE')")
    public ApiResponse<ListingDetailResponse> moderate(@PathVariable UUID id,
                                                       @Valid @RequestBody ListingModerationRequest request) {
        return ApiResponse.ok("Listing moderation recorded successfully",
                listingService.moderate(currentUser.id(), id, request.approved(), request.note()));
    }

    @Operation(summary = "Suspend an approved listing (administrator)")
    @PatchMapping("/{id}/suspend")
    @PreAuthorize("hasAuthority('LISTING_MODERATE')")
    public ApiResponse<ListingDetailResponse> suspend(@PathVariable UUID id,
                                                      @RequestParam(required = false) String note) {
        return ApiResponse.ok("Listing suspended successfully",
                listingService.suspend(currentUser.id(), id, note));
    }

    @Operation(summary = "Feature or unfeature a listing (administrator)")
    @PatchMapping("/{id}/featured")
    @PreAuthorize("hasAuthority('LISTING_MODERATE')")
    public ApiResponse<ListingDetailResponse> feature(@PathVariable UUID id,
                                                      @RequestParam boolean featured) {
        return ApiResponse.ok("Listing featured flag updated successfully",
                listingService.feature(currentUser.id(), id, featured));
    }

    private boolean isAdmin(Optional<UserPrincipal> principal) {
        return principal.map(userPrincipal -> userPrincipal.getAuthorities().stream()
                        .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")))
                .orElse(false);
    }
}
