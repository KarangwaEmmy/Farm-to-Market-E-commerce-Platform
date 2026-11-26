package com.farmtomarket.cart.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.buyer.entity.BuyerProfile;
import com.farmtomarket.buyer.repository.BuyerProfileRepository;
import com.farmtomarket.cart.dto.AddCartItemRequest;
import com.farmtomarket.cart.dto.CartItemResponse;
import com.farmtomarket.cart.dto.CartResponse;
import com.farmtomarket.cart.dto.UpdateCartItemRequest;
import com.farmtomarket.cart.entity.CartItem;
import com.farmtomarket.cart.entity.ShoppingCart;
import com.farmtomarket.cart.repository.CartItemRepository;
import com.farmtomarket.cart.repository.ShoppingCartRepository;
import com.farmtomarket.common.enums.ListingStatus;
import com.farmtomarket.common.exception.BadRequestException;
import com.farmtomarket.common.exception.BusinessRuleException;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.config.FinanceProperties;
import com.farmtomarket.inventory.service.InventoryService;
import com.farmtomarket.listing.entity.ProductListing;
import com.farmtomarket.listing.repository.ProductListingRepository;
import com.farmtomarket.listing.service.PricingService;

@Service
@RequiredArgsConstructor
public class CartService {

    private final ShoppingCartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final BuyerProfileRepository buyerProfileRepository;
    private final ProductListingRepository listingRepository;
    private final InventoryService inventoryService;
    private final PricingService pricingService;
    private final FinanceProperties finance;

    @Transactional
    public CartResponse getCart(Long userId) {
        BuyerProfile buyer = requireBuyer(userId);
        ShoppingCart cart = cartRepository.findForBuyer(buyer.getId())
                .orElseGet(() -> createCart(buyer));
        return toResponse(cart);
    }

    @Transactional
    public CartResponse addItem(Long userId, AddCartItemRequest request) {
        BuyerProfile buyer = requireBuyer(userId);
        ProductListing listing = loadAvailableListing(request.listingId());
        ShoppingCart cart = cartRepository.findForBuyer(buyer.getId())
                .orElseGet(() -> createCart(buyer));

        CartItem item = cart.getItems().stream()
                .filter(existing -> existing.getListing().getId().equals(listing.getId()))
                .findFirst()
                .orElse(null);
        BigDecimal targetQuantity = request.quantity();
        if (item != null) {
            targetQuantity = item.getQuantity().add(request.quantity());
        }
        ensurePurchasable(listing, targetQuantity);
        if (item == null) {
            item = new CartItem();
            item.setListing(listing);
            item.setQuantity(targetQuantity);
            cart.addItem(item);
        } else {
            item.setQuantity(targetQuantity);
        }
        cartRepository.save(cart);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse updateItem(Long userId, UUID itemId, UpdateCartItemRequest request) {
        CartItem item = loadItem(userId, itemId);
        ProductListing listing = item.getListing();
        ensurePurchasable(listing, request.quantity());
        item.setQuantity(request.quantity());
        cartItemRepository.save(item);
        return toResponse(item.getCart());
    }

    @Transactional
    public CartResponse removeItem(Long userId, UUID itemId) {
        CartItem item = loadItem(userId, itemId);
        ShoppingCart cart = item.getCart();
        cart.getItems().remove(item);
        cartRepository.save(cart);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse clear(Long userId) {
        BuyerProfile buyer = requireBuyer(userId);
        ShoppingCart cart = cartRepository.findForBuyer(buyer.getId()).orElseGet(() -> createCart(buyer));
        cart.getItems().clear();
        cartRepository.save(cart);
        return toResponse(cart);
    }

    public void ensurePurchasable(ProductListing listing, BigDecimal quantity) {
        if (listing.getStatus() != ListingStatus.APPROVED) {
            throw new BusinessRuleException("Listing '" + listing.getTitle() + "' is not available.");
        }
        if (listing.getExpiryDate() != null && listing.getExpiryDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Listing '" + listing.getTitle() + "' has expired.");
        }
        pricingService.validateOrderQuantity(listing, quantity);
        BigDecimal available = inventoryService.availableQuantity(listing);
        if (available.compareTo(quantity) < 0) {
            throw new BusinessRuleException("Only " + available.stripTrailingZeros().toPlainString()
                    + " " + listing.getUnit().getCode() + " of '" + listing.getTitle()
                    + "' are currently available.");
        }
    }

    private CartItem loadItem(Long userId, UUID itemId) {
        CartItem item = cartItemRepository.findByPublicIdAndCartBuyerId(itemId, requireBuyer(userId).getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found."));
        return item;
    }

    private ShoppingCart createCart(BuyerProfile buyer) {
        ShoppingCart cart = new ShoppingCart();
        cart.setBuyer(buyer);
        return cartRepository.save(cart);
    }

    private ProductListing loadAvailableListing(UUID publicId) {
        ProductListing listing = listingRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found."));
        if (listing.getStatus() != ListingStatus.APPROVED) {
            throw new BusinessRuleException("This listing is not currently available.");
        }
        return listing;
    }

    private BuyerProfile requireBuyer(Long userId) {
        return buyerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenOperationException("A buyer profile is required."));
    }

    private CartResponse toResponse(ShoppingCart cart) {
        List<CartItemResponse> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        boolean allValid = true;
        for (CartItem item : cart.getItems()) {
            ProductListing listing = item.getListing();
            BigDecimal available = inventoryService.availableQuantity(listing);
            BigDecimal unitPrice = null;
            BigDecimal lineTotal = null;
            String note = null;
            boolean valid = true;
            if (listing.getStatus() != ListingStatus.APPROVED) {
                valid = false;
                note = "Listing is no longer available.";
            } else if (listing.getExpiryDate() != null && listing.getExpiryDate().isBefore(LocalDate.now())) {
                valid = false;
                note = "Listing has expired.";
            } else {
                try {
                    PricingService.AppliedPrice price = pricingService.priceFor(listing, item.getQuantity());
                    unitPrice = price.unitPrice();
                    lineTotal = price.unitPrice().multiply(item.getQuantity()).setScale(2, RoundingMode.HALF_UP);
                } catch (BadRequestException ex) {
                    valid = false;
                    note = ex.getMessage();
                }
                if (valid && available.compareTo(item.getQuantity()) < 0) {
                    valid = false;
                    note = "Only " + available.stripTrailingZeros().toPlainString() + " "
                            + listing.getUnit().getCode() + " are available.";
                }
            }
            if (valid && lineTotal != null) {
                subtotal = subtotal.add(lineTotal);
            } else {
                allValid = false;
            }
            items.add(new CartItemResponse(
                    item.getPublicId(),
                    listing.getPublicId(),
                    listing.getTitle(),
                    listing.getProduct().getName(),
                    listing.getFarm().getName(),
                    listing.getFarmer().getBusinessName(),
                    listing.getFarmer().getPublicId(),
                    listing.getUnit().getCode(),
                    item.getQuantity(),
                    listing.getMinOrderQuantity(),
                    listing.getMaxOrderQuantity(),
                    available,
                    unitPrice,
                    lineTotal,
                    valid,
                    note));
        }
        return new CartResponse(cart.getPublicId(), items, items.size(), subtotal, finance.currency(), allValid);
    }
}
