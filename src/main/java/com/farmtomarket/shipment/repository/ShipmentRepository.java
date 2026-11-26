package com.farmtomarket.shipment.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.shipment.entity.Shipment;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    Optional<Shipment> findBySupplierOrderId(Long supplierOrderId);

    @EntityGraph(attributePaths = {"supplierOrder", "supplierOrder.order", "supplierOrder.order.buyer",
            "supplierOrder.order.buyer.user", "supplierOrder.farmer", "supplierOrder.farmer.user",
            "trackingEvents"})
    Optional<Shipment> findByPublicId(UUID publicId);
}
