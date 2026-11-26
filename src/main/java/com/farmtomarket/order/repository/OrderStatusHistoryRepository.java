package com.farmtomarket.order.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.order.entity.OrderStatusHistory;

public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, Long> {

    List<OrderStatusHistory> findByEntityTypeAndEntityIdOrderByCreatedAtAsc(String entityType, String entityId);
}
