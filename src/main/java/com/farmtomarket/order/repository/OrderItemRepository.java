package com.farmtomarket.order.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.order.entity.OrderItem;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrderIdOrderById(Long orderId);

    List<OrderItem> findBySupplierOrderIdOrderById(Long supplierOrderId);

    boolean existsByListingId(Long listingId);
}
