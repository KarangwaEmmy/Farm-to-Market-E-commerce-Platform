package com.farmtomarket.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.farmtomarket.common.enums.MovementType;
import com.farmtomarket.common.enums.ReservationStatus;
import com.farmtomarket.common.exception.BusinessRuleException;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.inventory.entity.Inventory;
import com.farmtomarket.inventory.entity.InventoryMovement;
import com.farmtomarket.inventory.entity.InventoryReservation;
import com.farmtomarket.inventory.repository.InventoryMovementRepository;
import com.farmtomarket.inventory.repository.InventoryRepository;
import com.farmtomarket.inventory.repository.InventoryReservationRepository;
import com.farmtomarket.listing.entity.ProductListing;
import com.farmtomarket.listing.repository.ProductListingRepository;
import com.farmtomarket.order.entity.OrderItem;
import com.farmtomarket.product.entity.MeasurementUnit;
import com.farmtomarket.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InventoryServiceTest {

    @Mock
    private InventoryRepository inventoryRepository;
    @Mock
    private InventoryMovementRepository movementRepository;
    @Mock
    private InventoryReservationRepository reservationRepository;
    @Mock
    private ProductListingRepository listingRepository;
    @Mock
    private FarmerProfileRepository farmerProfileRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private InventoryService inventoryService;

    private ProductListing listing;
    private Inventory inventory;
    private OrderItem orderItem;

    @BeforeEach
    void setUp() {
        MeasurementUnit unit = new MeasurementUnit();
        unit.setCode("KG");

        listing = org.mockito.Mockito.mock(ProductListing.class);
        when(listing.getId()).thenReturn(1L);
        when(listing.getTitle()).thenReturn("Tomatoes");
        when(listing.getUnit()).thenReturn(unit);

        inventory = new Inventory();
        inventory.setListing(listing);
        inventory.setQuantityOnHand(new BigDecimal("100"));
        inventory.setQuantityReserved(BigDecimal.ZERO);
        inventory.setLowStockThreshold(new BigDecimal("10"));

        when(inventoryRepository.findByListingIdForUpdate(1L)).thenReturn(Optional.of(inventory));

        orderItem = org.mockito.Mockito.mock(OrderItem.class);
        when(orderItem.getId()).thenReturn(99L);
    }

    @Test
    void reserveLocksStockAndCreatesActiveReservation() {
        InventoryReservation reservation = inventoryService.reserve(
                listing, orderItem, new BigDecimal("30"), null);

        assertEquals(new BigDecimal("30"), inventory.getQuantityReserved());
        assertEquals(ReservationStatus.ACTIVE, reservation.getStatus());
        assertEquals(0, new BigDecimal("30").compareTo(reservation.getQuantity()));

        ArgumentCaptor<InventoryMovement> movement = ArgumentCaptor.forClass(InventoryMovement.class);
        verify(movementRepository).save(movement.capture());
        assertEquals(MovementType.RESERVATION, movement.getValue().getMovementType());
        assertEquals(0, new BigDecimal("-30").compareTo(movement.getValue().getQuantityDelta()));
    }

    @Test
    void reservePreventsOversellingWhenReservationsConsumeStock() {
        inventory.setQuantityReserved(new BigDecimal("95"));

        assertThrows(BusinessRuleException.class,
                () -> inventoryService.reserve(listing, orderItem, new BigDecimal("6"), null));

        assertEquals(new BigDecimal("95"), inventory.getQuantityReserved());
        verify(reservationRepository, never()).save(any());
        verify(movementRepository, never()).save(any());
    }

    @Test
    void releaseRestoresAvailabilityForActiveReservation() {
        inventory.setQuantityReserved(new BigDecimal("30"));
        InventoryReservation reservation = activeReservation(new BigDecimal("30"));
        when(reservationRepository.findByOrderItemId(99L)).thenReturn(List.of(reservation));

        inventoryService.releaseForOrderItem(orderItem, null);

        assertEquals(0, BigDecimal.ZERO.compareTo(inventory.getQuantityReserved()));
        assertEquals(ReservationStatus.RELEASED, reservation.getStatus());
        assertNotNull(reservation.getReleasedAt());

        ArgumentCaptor<InventoryMovement> movement = ArgumentCaptor.forClass(InventoryMovement.class);
        verify(movementRepository).save(movement.capture());
        assertEquals(MovementType.RELEASE, movement.getValue().getMovementType());
        assertEquals(0, new BigDecimal("30").compareTo(movement.getValue().getQuantityDelta()));
    }

    @Test
    void confirmSaleConsumesPhysicalAndReservedStock() {
        inventory.setQuantityReserved(new BigDecimal("30"));
        InventoryReservation reservation = activeReservation(new BigDecimal("30"));
        when(reservationRepository.findByOrderItemId(99L)).thenReturn(List.of(reservation));

        inventoryService.confirmSaleForOrderItem(orderItem, null);

        assertEquals(0, new BigDecimal("70").compareTo(inventory.getQuantityOnHand()));
        assertEquals(0, BigDecimal.ZERO.compareTo(inventory.getQuantityReserved()));
        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());

        ArgumentCaptor<InventoryMovement> movement = ArgumentCaptor.forClass(InventoryMovement.class);
        verify(movementRepository).save(movement.capture());
        assertEquals(MovementType.SALE, movement.getValue().getMovementType());
        assertEquals(0, new BigDecimal("-30").compareTo(movement.getValue().getQuantityDelta()));
    }

    @Test
    void confirmSaleFailsWhenPhysicalStockIsMissing() {
        inventory.setQuantityOnHand(new BigDecimal("20"));
        inventory.setQuantityReserved(new BigDecimal("30"));
        when(reservationRepository.findByOrderItemId(99L))
                .thenReturn(List.of(activeReservation(new BigDecimal("30"))));

        assertThrows(BusinessRuleException.class,
                () -> inventoryService.confirmSaleForOrderItem(orderItem, null));

        assertEquals(0, new BigDecimal("20").compareTo(inventory.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("30").compareTo(inventory.getQuantityReserved()));
    }

    private InventoryReservation activeReservation(BigDecimal quantity) {
        InventoryReservation reservation = new InventoryReservation();
        reservation.setInventory(inventory);
        reservation.setQuantity(quantity);
        reservation.setStatus(ReservationStatus.ACTIVE);
        return reservation;
    }
}
