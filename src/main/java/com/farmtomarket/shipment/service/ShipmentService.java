package com.farmtomarket.shipment.service;

import java.time.Instant;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.farmtomarket.common.enums.ShipmentStatus;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.order.dto.ShipOrderRequest;
import com.farmtomarket.order.entity.SupplierOrder;
import com.farmtomarket.shipment.dto.ShipmentResponse;
import com.farmtomarket.shipment.dto.TrackingEventResponse;
import com.farmtomarket.shipment.entity.Shipment;
import com.farmtomarket.shipment.entity.ShipmentTrackingEvent;
import com.farmtomarket.shipment.repository.ShipmentRepository;

@Service
@RequiredArgsConstructor
public class ShipmentService {

    private final ShipmentRepository shipmentRepository;

    @Transactional
    public Shipment create(SupplierOrder supplierOrder, ShipOrderRequest request) {
        String deliveryAddress = supplierOrder.getOrder().getDeliveryAddress()
                + ", " + supplierOrder.getOrder().getDeliveryDistrict();
        if (deliveryAddress.length() > 500) {
            deliveryAddress = deliveryAddress.substring(0, 500);
        }
        Shipment shipment = new Shipment();
        shipment.setTrackingNumber(generateTrackingNumber(supplierOrder));
        shipment.setSupplierOrder(supplierOrder);
        shipment.setLogisticsProvider(request.logisticsProvider().trim());
        shipment.setDriverName(request.driverName());
        shipment.setDriverPhone(request.driverPhone());
        shipment.setStatus(ShipmentStatus.IN_TRANSIT);
        shipment.setPickupAddress(request.pickupAddress());
        shipment.setDeliveryAddress(deliveryAddress);
        shipment.setEstimatedDeliveryDate(request.estimatedDeliveryDate());
        shipment.addTrackingEvent(new ShipmentTrackingEvent(ShipmentStatus.IN_TRANSIT,
                "Shipment created and in transit", request.pickupAddress()));
        return shipmentRepository.save(shipment);
    }

    @Transactional
    public Shipment markDelivered(SupplierOrder supplierOrder) {
        Shipment shipment = shipmentRepository.findBySupplierOrderId(supplierOrder.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found for this order."));
        shipment.setStatus(ShipmentStatus.DELIVERED);
        shipment.setDeliveredAt(Instant.now());
        shipment.addTrackingEvent(new ShipmentTrackingEvent(ShipmentStatus.DELIVERED,
                "Shipment delivered to buyer", shipment.getDeliveryAddress()));
        return shipmentRepository.save(shipment);
    }

    @Transactional(readOnly = true)
    public ShipmentResponse get(Long actorId, boolean admin, UUID publicId) {
        Shipment shipment = shipmentRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found."));
        SupplierOrder supplierOrder = shipment.getSupplierOrder();
        boolean buyer = supplierOrder.getOrder().getBuyer().getUser().getId().equals(actorId);
        boolean farmer = supplierOrder.getFarmer().getUser().getId().equals(actorId);
        if (!admin && !buyer && !farmer) {
            throw new ForbiddenOperationException("You do not have access to this shipment.");
        }
        return toResponse(shipment);
    }

    @Transactional(readOnly = true)
    public ShipmentResponse findForSupplierOrder(SupplierOrder supplierOrder) {
        return shipmentRepository.findBySupplierOrderId(supplierOrder.getId())
                .map(this::toResponse)
                .orElse(null);
    }

    public ShipmentResponse toResponse(Shipment shipment) {
        return new ShipmentResponse(
                shipment.getPublicId(),
                shipment.getTrackingNumber(),
                shipment.getSupplierOrder().getPublicId(),
                shipment.getSupplierOrder().getOrder().getOrderNumber(),
                shipment.getStatus().name(),
                shipment.getLogisticsProvider(),
                shipment.getDriverName(),
                shipment.getDriverPhone(),
                shipment.getPickupAddress(),
                shipment.getDeliveryAddress(),
                shipment.getEstimatedDeliveryDate(),
                shipment.getDeliveredAt(),
                shipment.getTrackingEvents().stream()
                        .map(event -> new TrackingEventResponse(event.getStatus().name(),
                                event.getDescription(), event.getLocation(), event.getOccurredAt()))
                        .toList());
    }

    private String generateTrackingNumber(SupplierOrder supplierOrder) {
        String suffix = supplierOrder.getSupplierOrderNumber().replace("SO-", "");
        suffix = StringUtils.hasText(suffix) ? suffix : "000000000000";
        return "TRK-" + suffix + "-" + (int) (Math.random() * 900 + 100);
    }
}
