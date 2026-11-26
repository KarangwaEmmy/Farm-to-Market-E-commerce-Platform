package com.farmtomarket.inventory.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.common.enums.MovementType;
import com.farmtomarket.common.enums.ReservationStatus;
import com.farmtomarket.common.exception.BusinessRuleException;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.inventory.dto.InventoryMovementResponse;
import com.farmtomarket.inventory.dto.InventoryResponse;
import com.farmtomarket.inventory.dto.LowStockThresholdRequest;
import com.farmtomarket.inventory.dto.StockAdjustmentRequest;
import com.farmtomarket.inventory.entity.Inventory;
import com.farmtomarket.inventory.entity.InventoryMovement;
import com.farmtomarket.inventory.entity.InventoryReservation;
import com.farmtomarket.inventory.repository.InventoryMovementRepository;
import com.farmtomarket.inventory.repository.InventoryRepository;
import com.farmtomarket.inventory.repository.InventoryReservationRepository;
import com.farmtomarket.listing.entity.ProductListing;
import com.farmtomarket.listing.repository.ProductListingRepository;
import com.farmtomarket.order.entity.OrderItem;
import com.farmtomarket.user.entity.User;
import com.farmtomarket.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;
    private final InventoryReservationRepository reservationRepository;
    private final ProductListingRepository listingRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final UserRepository userRepository;

    @Transactional
    public Inventory initialize(ProductListing listing, BigDecimal initialQuantity,
                                BigDecimal lowStockThreshold, Long actorId) {
        Inventory inventory = new Inventory();
        inventory.setListing(listing);
        inventory.setQuantityOnHand(normalize(initialQuantity));
        inventory.setQuantityReserved(ZERO);
        inventory.setLowStockThreshold(normalize(lowStockThreshold));
        inventoryRepository.save(inventory);
        if (initialQuantity != null && initialQuantity.signum() > 0) {
            recordMovement(listing, MovementType.HARVEST, initialQuantity, "LISTING",
                    listing.getId(), "Initial stock", actorId);
        }
        return inventory;
    }

    @Transactional(readOnly = true)
    public BigDecimal availableQuantity(ProductListing listing) {
        return inventoryRepository.findByListingId(listing.getId())
                .map(Inventory::available)
                .orElse(ZERO);
    }

    @Transactional(readOnly = true)
    public InventoryResponse getForListing(Long actorId, boolean admin, UUID listingPublicId) {
        ProductListing listing = loadListing(listingPublicId);
        if (!admin) {
            requireOwner(listing, actorId);
        }
        Inventory inventory = inventoryRepository.findByListingId(listing.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No stock record exists for this listing."));
        return toResponse(inventory, listing);
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> listFarmerInventory(Long userId) {
        FarmerProfile farmer = requireFarmer(userId);
        return inventoryRepository.findByFarmerId(farmer.getId()).stream()
                .map(inventory -> toResponse(inventory, inventory.getListing()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> lowStock(Long userId, boolean admin) {
        Long farmerId = admin ? null : requireFarmer(userId).getId();
        return inventoryRepository.findLowStock(farmerId).stream()
                .map(inventory -> toResponse(inventory, inventory.getListing()))
                .toList();
    }

    @Transactional
    public InventoryResponse adjust(Long userId, StockAdjustmentRequest request) {
        if (request.type() != MovementType.ADJUSTMENT && request.type() != MovementType.HARVEST) {
            throw new BusinessRuleException(
                    "Manual stock movements must be of type HARVEST or ADJUSTMENT.");
        }
        if (request.quantityDelta() == null || request.quantityDelta().signum() == 0) {
            throw new BusinessRuleException("Stock adjustment quantity must be non-zero.");
        }
        ProductListing listing = loadListing(request.listingId());
        requireOwner(listing, userId);
        Inventory inventory = inventoryRepository.findByListingIdForUpdate(listing.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No stock record exists for this listing."));
        BigDecimal newOnHand = inventory.getQuantityOnHand().add(request.quantityDelta());
        if (newOnHand.signum() < 0) {
            throw new BusinessRuleException("Adjustment would make physical stock negative.");
        }
        if (newOnHand.compareTo(inventory.getQuantityReserved()) < 0) {
            throw new BusinessRuleException(
                    "Adjustment would leave less stock than currently reserved by open orders ("
                            + plain(inventory.getQuantityReserved()) + ").");
        }
        inventory.setQuantityOnHand(newOnHand);
        inventoryRepository.save(inventory);
        recordMovement(listing, request.type(), request.quantityDelta(), "MANUAL",
                null, request.note(), userId);
        return toResponse(inventory, listing);
    }

    @Transactional
    public InventoryResponse updateThreshold(Long userId, boolean admin, UUID listingPublicId,
                                             LowStockThresholdRequest request) {
        ProductListing listing = loadListing(listingPublicId);
        if (!admin) {
            requireOwner(listing, userId);
        }
        Inventory inventory = inventoryRepository.findByListingIdForUpdate(listing.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No stock record exists for this listing."));
        inventory.setLowStockThreshold(normalize(request.lowStockThreshold()));
        inventoryRepository.save(inventory);
        return toResponse(inventory, listing);
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryMovementResponse> movements(Long userId, boolean admin,
                                                              UUID listingPublicId, int page, int size) {
        Long farmerId = admin ? null : requireFarmer(userId).getId();
        Long listingId = null;
        if (listingPublicId != null) {
            ProductListing listing = loadListing(listingPublicId);
            if (!admin) {
                requireOwner(listing, userId);
            }
            listingId = listing.getId();
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size));
        Page<InventoryMovement> movements = movementRepository.search(farmerId, listingId, pageable);
        return PageResponse.from(movements, this::toMovementResponse);
    }

    /**
     * Reserves stock for an order item under a pessimistic lock. Must run inside
     * the checkout transaction, hence {@link Propagation#MANDATORY}.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public InventoryReservation reserve(ProductListing listing, OrderItem orderItem,
                                        BigDecimal quantity, Long actorId) {
        Inventory inventory = lockForListing(listing);
        if (inventory.available().compareTo(quantity) < 0) {
            throw new BusinessRuleException("Only " + plain(inventory.available()) + " "
                    + listing.getUnit().getCode() + " of '" + listing.getTitle()
                    + "' are available (requested " + plain(quantity) + ").");
        }
        inventory.setQuantityReserved(inventory.getQuantityReserved().add(quantity));
        inventoryRepository.save(inventory);

        InventoryReservation reservation = new InventoryReservation();
        reservation.setInventory(inventory);
        reservation.setOrderItem(orderItem);
        reservation.setQuantity(normalize(quantity));
        reservation.setStatus(ReservationStatus.ACTIVE);
        reservationRepository.save(reservation);
        recordMovement(listing, MovementType.RESERVATION, quantity.negate(), "ORDER_ITEM",
                orderItem.getId(), "Stock reserved for order", actorId);
        return reservation;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseForOrderItem(OrderItem orderItem, Long actorId) {
        List<InventoryReservation> reservations = activeReservations(orderItem);
        for (InventoryReservation reservation : reservations) {
            Inventory inventory = lockForListing(reservation.getInventory().getListing());
            inventory.setQuantityReserved(inventory.getQuantityReserved().subtract(reservation.getQuantity()));
            inventoryRepository.save(inventory);
            reservation.setStatus(ReservationStatus.RELEASED);
            reservation.setReleasedAt(Instant.now());
            reservationRepository.save(reservation);
            recordMovement(inventory.getListing(), MovementType.RELEASE, reservation.getQuantity(),
                    "ORDER_ITEM", orderItem.getId(), "Reservation released", actorId);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void confirmSaleForOrderItem(OrderItem orderItem, Long actorId) {
        List<InventoryReservation> reservations = activeReservations(orderItem);
        for (InventoryReservation reservation : reservations) {
            Inventory inventory = lockForListing(reservation.getInventory().getListing());
            if (inventory.getQuantityOnHand().compareTo(reservation.getQuantity()) < 0) {
                throw new BusinessRuleException("Physical stock is too low to fulfil order item "
                        + orderItem.getId() + ".");
            }
            inventory.setQuantityOnHand(inventory.getQuantityOnHand().subtract(reservation.getQuantity()));
            inventory.setQuantityReserved(inventory.getQuantityReserved().subtract(reservation.getQuantity()));
            inventoryRepository.save(inventory);
            reservation.setStatus(ReservationStatus.CONFIRMED);
            reservationRepository.save(reservation);
            recordMovement(inventory.getListing(), MovementType.SALE, reservation.getQuantity().negate(),
                    "ORDER_ITEM", orderItem.getId(), "Sale finalised on delivery", actorId);
        }
    }

    private List<InventoryReservation> activeReservations(OrderItem orderItem) {
        return reservationRepository.findByOrderItemId(orderItem.getId()).stream()
                .filter(reservation -> reservation.getStatus() == ReservationStatus.ACTIVE)
                .sorted(Comparator.comparing(reservation -> reservation.getInventory().getListing().getId()))
                .toList();
    }

    private Inventory lockForListing(ProductListing listing) {
        return inventoryRepository.findByListingIdForUpdate(listing.getId())
                .orElseThrow(() -> new BusinessRuleException(
                        "Listing '" + listing.getTitle() + "' has no stock record."));
    }

    private void recordMovement(ProductListing listing, MovementType type, BigDecimal delta,
                                String referenceType, Long referenceId, String note, Long actorId) {
        InventoryMovement movement = new InventoryMovement();
        movement.setListing(listing);
        movement.setMovementType(type);
        movement.setQuantityDelta(normalize(delta));
        movement.setReferenceType(referenceType);
        movement.setReferenceId(referenceId);
        movement.setNote(note);
        if (actorId != null) {
            movement.setCreatedBy(userRepository.getReferenceById(actorId));
        }
        movementRepository.save(movement);
    }

    private ProductListing loadListing(UUID publicId) {
        return listingRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found."));
    }

    private FarmerProfile requireFarmer(Long userId) {
        return farmerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenOperationException("A farmer profile is required."));
    }

    private void requireOwner(ProductListing listing, Long actorId) {
        if (actorId == null || !listing.getFarmer().getUser().getId().equals(actorId)) {
            throw new ForbiddenOperationException("You do not own this listing.");
        }
    }

    private InventoryResponse toResponse(Inventory inventory, ProductListing listing) {
        return new InventoryResponse(
                inventory.getPublicId(),
                listing.getPublicId(),
                listing.getTitle(),
                listing.getProduct().getName(),
                listing.getUnit().getCode(),
                listing.getFarmer().getBusinessName(),
                listing.getStatus().name(),
                inventory.getQuantityOnHand(),
                inventory.getQuantityReserved(),
                inventory.available(),
                inventory.getLowStockThreshold(),
                inventory.isLowStock());
    }

    private InventoryMovementResponse toMovementResponse(InventoryMovement movement) {
        ProductListing listing = movement.getListing();
        String actor = Optional.ofNullable(movement.getCreatedBy()).map(User::getEmail).orElse(null);
        return new InventoryMovementResponse(
                movement.getId(),
                listing.getPublicId(),
                listing.getTitle(),
                movement.getMovementType().name(),
                movement.getQuantityDelta(),
                movement.getReferenceType(),
                movement.getReferenceId(),
                movement.getNote(),
                actor,
                movement.getCreatedAt());
    }

    private BigDecimal normalize(BigDecimal value) {
        if (value == null) {
            return ZERO;
        }
        return value.setScale(3, RoundingMode.HALF_UP);
    }

    private String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }
}
