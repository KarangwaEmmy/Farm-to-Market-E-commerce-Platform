package com.farmtomarket.inventory.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.inventory.entity.InventoryReservation;

public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, Long> {

    List<InventoryReservation> findByOrderItemId(Long orderItemId);

    Optional<InventoryReservation> findByOrderItemIdAndStatus(Long orderItemId,
                                                              com.farmtomarket.common.enums.ReservationStatus status);

    void deleteByInventoryId(Long inventoryId);
}
