package com.farmtomarket.order.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmtomarket.common.enums.OrderStatus;
import com.farmtomarket.order.entity.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = {"buyer", "buyer.user"})
    Optional<Order> findByPublicId(UUID publicId);

    @EntityGraph(attributePaths = {"buyer", "buyer.user"})
    Page<Order> findByBuyerId(Long buyerId, Pageable pageable);

    @EntityGraph(attributePaths = {"buyer", "buyer.user"})
    Page<Order> findByBuyerIdAndStatus(Long buyerId, OrderStatus status, Pageable pageable);

    Optional<Order> findByIdempotencyKeyAndBuyerId(UUID idempotencyKey, Long buyerId);

    long countByBuyerId(Long buyerId);

    long countByBuyerIdAndStatus(Long buyerId, OrderStatus status);

    long countByStatus(OrderStatus status);

    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.status <> :cancelled")
    BigDecimal sumMarketplaceSales(@Param("cancelled") OrderStatus cancelled);

    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.buyer.id = :buyerId and o.status <> :cancelled")
    BigDecimal sumBuyerSpend(@Param("buyerId") Long buyerId, @Param("cancelled") OrderStatus cancelled);

    @Query("""
            select o from Order o
            where o.placedAt >= :from and o.placedAt < :to
            order by o.placedAt desc
            """)
    java.util.List<Order> findInPeriod(@Param("from") Instant from, @Param("to") Instant to);

    long countByPlacedAtBetween(Instant from, Instant to);
}
