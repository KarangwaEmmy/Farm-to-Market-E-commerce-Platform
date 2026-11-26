package com.farmtomarket.listing.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.farmtomarket.audit.service.AuditService;
import com.farmtomarket.category.entity.ProductCategory;
import com.farmtomarket.category.repository.ProductCategoryRepository;
import com.farmtomarket.common.enums.FarmerVerificationStatus;
import com.farmtomarket.common.enums.ListingStatus;
import com.farmtomarket.common.exception.BadRequestException;
import com.farmtomarket.common.exception.BusinessRuleException;
import com.farmtomarket.common.exception.ConflictException;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.config.FinanceProperties;
import com.farmtomarket.farm.entity.Farm;
import com.farmtomarket.farm.repository.FarmRepository;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.inventory.entity.Inventory;
import com.farmtomarket.inventory.repository.InventoryMovementRepository;
import com.farmtomarket.inventory.repository.InventoryRepository;
import com.farmtomarket.inventory.repository.InventoryReservationRepository;
import com.farmtomarket.inventory.service.InventoryService;
import com.farmtomarket.listing.dto.ListingDetailResponse;
import com.farmtomarket.listing.dto.ListingRequest;
import com.farmtomarket.listing.dto.ListingSummaryResponse;
import com.farmtomarket.listing.dto.PriceHistoryResponse;
import com.farmtomarket.listing.dto.PriceQuoteResponse;
import com.farmtomarket.listing.dto.PriceTierRequest;
import com.farmtomarket.listing.dto.PriceTierResponse;
import com.farmtomarket.listing.entity.ListingPriceTier;
import com.farmtomarket.listing.entity.PriceHistory;
import com.farmtomarket.listing.entity.ProductListing;
import com.farmtomarket.listing.repository.PriceHistoryRepository;
import com.farmtomarket.listing.repository.ProductListingRepository;
import com.farmtomarket.order.repository.OrderItemRepository;
import com.farmtomarket.product.entity.MeasurementUnit;
import com.farmtomarket.product.entity.Product;
import com.farmtomarket.product.repository.MeasurementUnitRepository;
import com.farmtomarket.product.repository.ProductRepository;
import com.farmtomarket.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class ListingService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final ProductListingRepository listingRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final ProductRepository productRepository;
    private final FarmRepository farmRepository;
    private final MeasurementUnitRepository unitRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final ProductCategoryRepository categoryRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;
    private final InventoryReservationRepository reservationRepository;
    private final OrderItemRepository orderItemRepository;
    private final InventoryService inventoryService;
    private final PricingService pricingService;
    private final AuditService auditService;
    private final FinanceProperties finance;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<ListingSummaryResponse> search(String query, UUID categoryId, UUID farmerId,
                                                       String district, BigDecimal minPrice, BigDecimal maxPrice,
                                                       Boolean organic, Long gradeId, Boolean featured,
                                                       Boolean inStock, String sort, int page, int size) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("minPrice cannot be greater than maxPrice.");
        }
        boolean categoryFilter = categoryId != null;
        List<Long> categoryIds = List.of();
        if (categoryFilter) {
            ProductCategory category = categoryRepository.findByPublicId(categoryId)
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found."));
            categoryIds = collectCategoryIds(category);
        }
        String q = StringUtils.hasText(query) ? "%" + query.trim().toLowerCase() + "%" : null;
        String normalizedDistrict = StringUtils.hasText(district) ? district.trim().toLowerCase() : null;
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size), sortFor(sort));
        Page<ListingSummaryResponse> results = listingRepository.search(q, categoryFilter, categoryIds,
                farmerId, normalizedDistrict, organic, gradeId, featured, minPrice, maxPrice,
                Boolean.TRUE.equals(inStock), pageable);
        return PageResponse.from(results);
    }

    @Transactional(readOnly = true)
    public PageResponse<ListingSummaryResponse> mine(Long userId, ListingStatus status, int page, int size) {
        FarmerProfile farmer = requireFarmer(userId);
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<ProductListing> listings = listingRepository.findFarmerListings(farmer.getId(), status, pageable);
        Map<Long, Inventory> inventories = new HashMap<>();
        for (Inventory inventory : inventoryRepository.findByFarmerId(farmer.getId())) {
            inventories.put(inventory.getListing().getId(), inventory);
        }
        return PageResponse.from(listings, listing -> toSummary(listing,
                inventories.containsKey(listing.getId())
                        ? inventories.get(listing.getId()).available()
                        : ZERO));
    }

    @Transactional(readOnly = true)
    public ListingDetailResponse detail(Long actorId, boolean admin, UUID publicId) {
        ProductListing listing = load(publicId);
        boolean owner = actorId != null && listing.getFarmer().getUser().getId().equals(actorId);
        boolean publiclyVisible = listing.getStatus() == ListingStatus.APPROVED
                && (listing.getExpiryDate() == null || !listing.getExpiryDate().isBefore(LocalDate.now()));
        if (!publiclyVisible && !owner && !admin) {
            throw new ResourceNotFoundException("Listing not found or not yet published.");
        }
        return toDetail(listing);
    }

    @Transactional
    public ListingDetailResponse create(Long userId, ListingRequest request) {
        FarmerProfile farmer = requireApprovedFarmer(userId);
        Farm farm = loadOwnedFarm(request.farmId(), userId);
        Product product = loadProduct(request.productId());
        MeasurementUnit unit = loadUnit(request.unitId());
        validateRequest(request);

        ProductListing listing = new ProductListing();
        listing.setFarmer(farmer);
        listing.setFarm(farm);
        listing.setProduct(product);
        listing.setUnit(unit);
        listing.setCurrency(finance.currency());
        applyRequest(listing, request);
        listing.setStatus(ListingStatus.PENDING_APPROVAL);
        listing.setSoldQuantity(ZERO);
        listing.setFeatured(false);
        listingRepository.save(listing);

        inventoryService.initialize(listing,
                request.initialQuantity() == null ? ZERO : request.initialQuantity(),
                request.lowStockThreshold(), userId);
        priceHistoryRepository.save(new PriceHistory(listing, listing.getBasePrice(),
                userRepository.getReferenceById(userId)));
        auditService.log(userId, "LISTING_CREATE", "ProductListing", listing.getPublicId().toString(),
                "Listing submitted for approval: " + listing.getTitle());
        return toDetail(listing);
    }

    @Transactional
    public ListingDetailResponse update(Long userId, UUID publicId, ListingRequest request) {
        ProductListing listing = load(publicId);
        requireOwner(listing, userId);
        if (listing.getStatus() == ListingStatus.SUSPENDED) {
            throw new BusinessRuleException("Suspended listings cannot be edited. Contact an administrator.");
        }
        Farm farm = loadOwnedFarm(request.farmId(), userId);
        Product product = loadProduct(request.productId());
        MeasurementUnit unit = loadUnit(request.unitId());
        validateRequest(request);

        boolean priceChanged = listing.getBasePrice().compareTo(request.basePrice()) != 0;
        listing.setFarm(farm);
        listing.setProduct(product);
        listing.setUnit(unit);
        applyRequest(listing, request);
        if (listing.getStatus() != ListingStatus.DRAFT) {
            listing.setStatus(ListingStatus.PENDING_APPROVAL);
            listing.setPublishedAt(null);
            listing.setModerationNote(null);
        }
        listingRepository.save(listing);
        if (priceChanged) {
            priceHistoryRepository.save(new PriceHistory(listing, listing.getBasePrice(),
                    userRepository.getReferenceById(userId)));
        }
        auditService.log(userId, "LISTING_UPDATE", "ProductListing", listing.getPublicId().toString(),
                "Listing updated: " + listing.getTitle());
        return toDetail(listing);
    }

    @Transactional
    public ListingDetailResponse submit(Long userId, UUID publicId) {
        ProductListing listing = load(publicId);
        requireOwner(listing, userId);
        if (listing.getStatus() != ListingStatus.DRAFT && listing.getStatus() != ListingStatus.REJECTED) {
            throw new BusinessRuleException("Only draft or rejected listings can be submitted for approval.");
        }
        listing.setStatus(ListingStatus.PENDING_APPROVAL);
        listing.setModerationNote(null);
        listingRepository.save(listing);
        auditService.log(userId, "LISTING_SUBMIT", "ProductListing", listing.getPublicId().toString(),
                "Listing submitted for moderation.");
        return toDetail(listing);
    }

    @Transactional
    public ListingDetailResponse moderate(Long adminId, UUID publicId, boolean approved, String note) {
        ProductListing listing = load(publicId);
        if (listing.getStatus() != ListingStatus.PENDING_APPROVAL
                && listing.getStatus() != ListingStatus.SUSPENDED) {
            throw new BusinessRuleException("Only listings awaiting approval can be moderated.");
        }
        if (approved) {
            listing.setStatus(ListingStatus.APPROVED);
            listing.setPublishedAt(Instant.now());
            listing.setModerationNote(note);
        } else {
            if (!StringUtils.hasText(note)) {
                throw new BadRequestException("A rejection reason is required.");
            }
            listing.setStatus(ListingStatus.REJECTED);
            listing.setModerationNote(note);
        }
        listingRepository.save(listing);
        auditService.log(adminId, approved ? "LISTING_APPROVE" : "LISTING_REJECT", "ProductListing",
                listing.getPublicId().toString(), "Status=" + listing.getStatus() + ", note=" + note);
        return toDetail(listing);
    }

    @Transactional
    public ListingDetailResponse suspend(Long adminId, UUID publicId, String note) {
        ProductListing listing = load(publicId);
        if (listing.getStatus() != ListingStatus.APPROVED) {
            throw new BusinessRuleException("Only approved listings can be suspended.");
        }
        listing.setStatus(ListingStatus.SUSPENDED);
        listing.setModerationNote(note);
        listingRepository.save(listing);
        auditService.log(adminId, "LISTING_SUSPEND", "ProductListing", listing.getPublicId().toString(), note);
        return toDetail(listing);
    }

    @Transactional
    public ListingDetailResponse feature(Long adminId, UUID publicId, boolean featured) {
        ProductListing listing = load(publicId);
        if (listing.getStatus() != ListingStatus.APPROVED) {
            throw new BusinessRuleException("Only approved listings can be featured.");
        }
        listing.setFeatured(featured);
        listingRepository.save(listing);
        auditService.log(adminId, featured ? "LISTING_FEATURE" : "LISTING_UNFEATURE", "ProductListing",
                listing.getPublicId().toString(), "Featured=" + featured);
        return toDetail(listing);
    }

    @Transactional
    public void delete(Long userId, UUID publicId) {
        ProductListing listing = load(publicId);
        requireOwner(listing, userId);
        if (listing.getStatus() != ListingStatus.DRAFT && listing.getStatus() != ListingStatus.REJECTED) {
            throw new BusinessRuleException("Only draft or rejected listings can be deleted.");
        }
        if (orderItemRepository.existsByListingId(listing.getId())) {
            throw new ConflictException("This listing has order history and cannot be deleted. Suspend it instead.");
        }
        Inventory inventory = inventoryRepository.findByListingId(listing.getId()).orElse(null);
        movementRepository.deleteByListingId(listing.getId());
        priceHistoryRepository.deleteByListingId(listing.getId());
        if (inventory != null) {
            reservationRepository.deleteByInventoryId(inventory.getId());
            inventoryRepository.delete(inventory);
        }
        listingRepository.delete(listing);
        auditService.log(userId, "LISTING_DELETE", "ProductListing", publicId.toString(),
                "Listing deleted: " + listing.getTitle());
    }

    @Transactional(readOnly = true)
    public PriceQuoteResponse priceQuote(UUID publicId, BigDecimal quantity) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new BadRequestException("Quantity must be greater than zero.");
        }
        ProductListing listing = load(publicId);
        if (listing.getStatus() != ListingStatus.APPROVED) {
            throw new BusinessRuleException("This listing is not currently available.");
        }
        if (listing.getExpiryDate() != null && listing.getExpiryDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("This listing has expired.");
        }
        Inventory inventory = inventoryRepository.findByListingId(listing.getId())
                .orElseThrow(() -> new BusinessRuleException("This listing has no stock record."));
        PricingService.AppliedPrice price = pricingService.priceFor(listing, quantity);
        BigDecimal subtotal = price.unitPrice().multiply(quantity).setScale(2, RoundingMode.HALF_UP);
        return new PriceQuoteResponse(listing.getPublicId(), quantity, price.unitPrice(), subtotal,
                price.tierDescription(), listing.getCurrency(), inventory.available());
    }

    @Transactional(readOnly = true)
    public List<PriceHistoryResponse> priceHistory(Long actorId, boolean admin, UUID publicId) {
        ProductListing listing = load(publicId);
        if (!admin && !listing.getFarmer().getUser().getId().equals(actorId)) {
            throw new ForbiddenOperationException("You cannot view the price history of this listing.");
        }
        return priceHistoryRepository.findByListingIdOrderByEffectiveFromDesc(listing.getId()).stream()
                .map(history -> new PriceHistoryResponse(history.getUnitPrice(), history.getEffectiveFrom(),
                        history.getCreatedBy() == null ? "system" : history.getCreatedBy().getEmail()))
                .toList();
    }

    private void applyRequest(ProductListing listing, ListingRequest request) {
        listing.setTitle(request.title().trim());
        listing.setDescription(request.description());
        listing.setImageUrl(request.imageUrl());
        listing.setBasePrice(request.basePrice().setScale(2, RoundingMode.HALF_UP));
        listing.setMinOrderQuantity(request.minOrderQuantity() == null
                ? BigDecimal.ONE : request.minOrderQuantity());
        listing.setMaxOrderQuantity(request.maxOrderQuantity());
        listing.setHarvestDate(request.harvestDate());
        listing.setExpiryDate(request.expiryDate());
        listing.getPriceTiers().clear();
        if (request.priceTiers() != null) {
            for (PriceTierRequest tierRequest : request.priceTiers()) {
                ListingPriceTier tier = new ListingPriceTier();
                tier.setMinQuantity(tierRequest.minQuantity());
                tier.setMaxQuantity(tierRequest.maxQuantity());
                tier.setUnitPrice(tierRequest.unitPrice().setScale(2, RoundingMode.HALF_UP));
                listing.addPriceTier(tier);
            }
        }
    }

    private void validateRequest(ListingRequest request) {
        BigDecimal min = request.minOrderQuantity() == null ? BigDecimal.ONE : request.minOrderQuantity();
        if (request.maxOrderQuantity() != null && request.maxOrderQuantity().compareTo(min) < 0) {
            throw new BadRequestException("maxOrderQuantity must be greater than or equal to minOrderQuantity.");
        }
        if (request.harvestDate() != null && request.expiryDate() != null
                && request.expiryDate().isBefore(request.harvestDate())) {
            throw new BadRequestException("expiryDate cannot be before harvestDate.");
        }
        if (request.expiryDate() != null && request.expiryDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("expiryDate cannot be in the past.");
        }
        validateTiers(request.priceTiers());
    }

    private void validateTiers(List<PriceTierRequest> tiers) {
        if (tiers == null || tiers.isEmpty()) {
            return;
        }
        List<PriceTierRequest> sorted = new ArrayList<>(tiers);
        sorted.sort((a, b) -> a.minQuantity().compareTo(b.minQuantity()));
        BigDecimal previousMax = null;
        for (int i = 0; i < sorted.size(); i++) {
            PriceTierRequest tier = sorted.get(i);
            if (tier.maxQuantity() != null && tier.maxQuantity().compareTo(tier.minQuantity()) <= 0) {
                throw new BadRequestException("Price tier maxQuantity must be greater than minQuantity.");
            }
            if (i > 0) {
                if (previousMax == null) {
                    throw new BadRequestException("An open-ended price tier must be the last tier.");
                }
                if (tier.minQuantity().compareTo(previousMax) <= 0) {
                    throw new BadRequestException("Price tiers must not overlap.");
                }
            }
            previousMax = tier.maxQuantity();
        }
    }

    private List<Long> collectCategoryIds(ProductCategory root) {
        List<Long> ids = new ArrayList<>();
        Deque<ProductCategory> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            ProductCategory current = queue.poll();
            ids.add(current.getId());
            queue.addAll(categoryRepository.findByParentIdOrderByNameAsc(current.getId()));
        }
        return ids;
    }

    private ListingSummaryResponse toSummary(ProductListing listing, BigDecimal available) {
        return new ListingSummaryResponse(
                listing.getPublicId(),
                listing.getTitle(),
                listing.getProduct().getName(),
                listing.getProduct().getCategory().getName(),
                listing.getFarm().getName(),
                listing.getFarm().getDistrict(),
                listing.getFarmer().getBusinessName(),
                listing.getFarmer().getPublicId(),
                listing.getBasePrice(),
                listing.getCurrency(),
                listing.getUnit().getCode(),
                available,
                listing.getMinOrderQuantity(),
                listing.getMaxOrderQuantity(),
                listing.getHarvestDate(),
                listing.getImageUrl(),
                listing.getProduct().isOrganic(),
                listing.getProduct().getGrade().getLabel(),
                listing.isFeatured(),
                listing.getSoldQuantity(),
                listing.getPublishedAt());
    }

    private ListingDetailResponse toDetail(ProductListing listing) {
        BigDecimal available = inventoryService.availableQuantity(listing);
        List<PriceTierResponse> tiers = listing.getPriceTiers().stream()
                .map(tier -> new PriceTierResponse(tier.getMinQuantity(), tier.getMaxQuantity(),
                        tier.getUnitPrice()))
                .toList();
        return new ListingDetailResponse(
                listing.getPublicId(),
                listing.getTitle(),
                listing.getDescription(),
                listing.getProduct().getName(),
                listing.getProduct().getPublicId(),
                listing.getProduct().getCategory().getName(),
                listing.getFarmer().getBusinessName(),
                listing.getFarmer().getPublicId(),
                listing.getFarm().getName(),
                listing.getFarm().getDistrict(),
                listing.getFarm().getSector(),
                listing.getFarm().getLatitude(),
                listing.getFarm().getLongitude(),
                listing.getUnit().getCode(),
                listing.getBasePrice(),
                listing.getCurrency(),
                listing.getMinOrderQuantity(),
                listing.getMaxOrderQuantity(),
                available,
                listing.getHarvestDate(),
                listing.getExpiryDate(),
                listing.getImageUrl(),
                listing.getProduct().isOrganic(),
                listing.getProduct().getGrade().getLabel(),
                listing.isFeatured(),
                listing.getSoldQuantity(),
                listing.getStatus().name(),
                listing.getPublishedAt(),
                tiers);
    }

    private ProductListing load(UUID publicId) {
        return listingRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found."));
    }

    private FarmerProfile requireFarmer(Long userId) {
        return farmerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenOperationException("A farmer profile is required."));
    }

    private FarmerProfile requireApprovedFarmer(Long userId) {
        FarmerProfile farmer = requireFarmer(userId);
        if (farmer.getVerificationStatus() != FarmerVerificationStatus.APPROVED) {
            throw new ForbiddenOperationException(
                    "Your farmer profile must be approved before you can publish listings.");
        }
        return farmer;
    }

    private void requireOwner(ProductListing listing, Long userId) {
        if (userId == null || !listing.getFarmer().getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not own this listing.");
        }
    }

    private Farm loadOwnedFarm(UUID farmId, Long userId) {
        return farmRepository.findByPublicIdAndFarmerUserId(farmId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farm not found for this farmer."));
    }

    private Product loadProduct(UUID productId) {
        Product product = productRepository.findByPublicId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found."));
        if (!product.isActive()) {
            throw new BusinessRuleException("The selected product is no longer active.");
        }
        return product;
    }

    private MeasurementUnit loadUnit(Long unitId) {
        MeasurementUnit unit = unitRepository.findById(unitId)
                .orElseThrow(() -> new ResourceNotFoundException("Measurement unit not found."));
        if (!unit.isActive()) {
            throw new BusinessRuleException("The selected measurement unit is inactive.");
        }
        return unit;
    }

    private Sort sortFor(String sort) {
        String key = sort == null ? "" : sort.trim().toLowerCase();
        return switch (key) {
            case "price_asc" -> Sort.by(Sort.Order.desc("featured"), Sort.Order.asc("basePrice"));
            case "price_desc" -> Sort.by(Sort.Order.desc("featured"), Sort.Order.desc("basePrice"));
            case "popularity", "best_selling" -> Sort.by(Sort.Order.desc("featured"),
                    Sort.Order.desc("soldQuantity"));
            case "harvest_date" -> Sort.by(Sort.Order.desc("featured"), Sort.Order.asc("harvestDate"));
            case "newest" -> Sort.by(Sort.Order.desc("featured"), Sort.Order.desc("publishedAt"));
            default -> Sort.by(Sort.Order.desc("featured"), Sort.Order.desc("publishedAt"));
        };
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }
}
