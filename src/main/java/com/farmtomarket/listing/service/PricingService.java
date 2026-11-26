package com.farmtomarket.listing.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;

import com.farmtomarket.common.exception.BadRequestException;
import com.farmtomarket.listing.entity.ListingPriceTier;
import com.farmtomarket.listing.entity.ProductListing;

/**
 * Resolves the unit price for a listing given a quantity using the tiered
 * pricing table, falling back to the listing base price outside of tiers.
 */
@Service
public class PricingService {

    public record AppliedPrice(BigDecimal unitPrice, String tierDescription) {
    }

    public void validateOrderQuantity(ProductListing listing, BigDecimal quantity) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new BadRequestException("Quantity must be greater than zero.");
        }
        if (listing.getMinOrderQuantity() != null
                && quantity.compareTo(listing.getMinOrderQuantity()) < 0) {
            throw new BadRequestException("Minimum order quantity for this listing is "
                    + plain(listing.getMinOrderQuantity()) + " " + listing.getUnit().getCode() + ".");
        }
        if (listing.getMaxOrderQuantity() != null
                && quantity.compareTo(listing.getMaxOrderQuantity()) > 0) {
            throw new BadRequestException("Maximum order quantity for this listing is "
                    + plain(listing.getMaxOrderQuantity()) + " " + listing.getUnit().getCode() + ".");
        }
    }

    public AppliedPrice priceFor(ProductListing listing, BigDecimal quantity) {
        validateOrderQuantity(listing, quantity);
        for (ListingPriceTier tier : listing.getPriceTiers()) {
            boolean aboveMin = quantity.compareTo(tier.getMinQuantity()) >= 0;
            boolean belowMax = tier.getMaxQuantity() == null
                    || quantity.compareTo(tier.getMaxQuantity()) <= 0;
            if (aboveMin && belowMax) {
                String description = tier.getMaxQuantity() == null
                        ? plain(tier.getMinQuantity()) + "+ " + listing.getUnit().getCode()
                        : plain(tier.getMinQuantity()) + " - " + plain(tier.getMaxQuantity())
                                + " " + listing.getUnit().getCode();
                return new AppliedPrice(tier.getUnitPrice().setScale(2, RoundingMode.HALF_UP), description);
            }
        }
        return new AppliedPrice(listing.getBasePrice().setScale(2, RoundingMode.HALF_UP), "Standard price");
    }

    public BigDecimal resolveUnitPrice(ProductListing listing, BigDecimal quantity) {
        return priceFor(listing, quantity).unitPrice();
    }

    private String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
