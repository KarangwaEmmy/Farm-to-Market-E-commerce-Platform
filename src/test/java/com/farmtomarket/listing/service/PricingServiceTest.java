package com.farmtomarket.listing.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.farmtomarket.common.exception.BadRequestException;
import com.farmtomarket.listing.entity.ListingPriceTier;
import com.farmtomarket.listing.entity.ProductListing;
import com.farmtomarket.product.entity.MeasurementUnit;

class PricingServiceTest {

    private final PricingService pricingService = new PricingService();
    private ProductListing listing;

    @BeforeEach
    void setUp() {
        listing = new ProductListing();
        listing.setTitle("Tomatoes");
        listing.setBasePrice(new BigDecimal("1000.00"));
        listing.setMinOrderQuantity(new BigDecimal("10"));
        listing.setMaxOrderQuantity(new BigDecimal("500"));
        listing.setUnit(unit("KG"));
        listing.addPriceTier(tier("10", "49", "900"));
        listing.addPriceTier(tier("50", "99", "800"));
        listing.addPriceTier(tier("100", null, "700"));
    }

    @Test
    void appliesTierForQuantityAtLowerBoundary() {
        PricingService.AppliedPrice price = pricingService.priceFor(listing, new BigDecimal("10"));

        assertEquals(new BigDecimal("900.00"), price.unitPrice());
        assertEquals("10 - 49 KG", price.tierDescription());
    }

    @Test
    void appliesTierForQuantityAtUpperBoundary() {
        assertEquals(new BigDecimal("900.00"),
                pricingService.priceFor(listing, new BigDecimal("49")).unitPrice());
        assertEquals(new BigDecimal("800.00"),
                pricingService.priceFor(listing, new BigDecimal("50")).unitPrice());
        assertEquals(new BigDecimal("800.00"),
                pricingService.priceFor(listing, new BigDecimal("99")).unitPrice());
    }

    @Test
    void appliesOpenEndedTierForLargeQuantities() {
        PricingService.AppliedPrice price = pricingService.priceFor(listing, new BigDecimal("500"));

        assertEquals(new BigDecimal("700.00"), price.unitPrice());
        assertEquals("100+ KG", price.tierDescription());
    }

    @Test
    void fallsBackToBasePriceWhenNoTierMatches() {
        listing.getPriceTiers().clear();
        listing.setMinOrderQuantity(null);
        listing.setMaxOrderQuantity(null);

        PricingService.AppliedPrice price = pricingService.priceFor(listing, new BigDecimal("5000"));

        assertEquals(new BigDecimal("1000.00"), price.unitPrice());
        assertEquals("Standard price", price.tierDescription());
    }

    @Test
    void rejectsQuantitiesBelowMinimumOrder() {
        assertThrows(BadRequestException.class,
                () -> pricingService.priceFor(listing, new BigDecimal("9")));
    }

    @Test
    void rejectsQuantitiesAboveMaximumOrder() {
        assertThrows(BadRequestException.class,
                () -> pricingService.priceFor(listing, new BigDecimal("501")));
    }

    @Test
    void rejectsNonPositiveQuantities() {
        assertThrows(BadRequestException.class,
                () -> pricingService.validateOrderQuantity(listing, BigDecimal.ZERO));
        assertThrows(BadRequestException.class,
                () -> pricingService.validateOrderQuantity(listing, null));
    }

    private ListingPriceTier tier(String min, String max, String price) {
        ListingPriceTier tier = new ListingPriceTier();
        tier.setMinQuantity(new BigDecimal(min));
        tier.setMaxQuantity(max == null ? null : new BigDecimal(max));
        tier.setUnitPrice(new BigDecimal(price));
        return tier;
    }

    private MeasurementUnit unit(String code) {
        MeasurementUnit unit = new MeasurementUnit();
        unit.setCode(code);
        return unit;
    }
}
