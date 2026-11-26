package com.farmtomarket.order.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmtomarket.common.enums.SupplierOrderStatus;
import com.farmtomarket.order.entity.SupplierOrder;

public interface SupplierOrderRepository extends JpaRepository<SupplierOrder, Long> {

    @EntityGraph(attributePaths = {"order", "order.buyer", "order.buyer.user", "farmer", "farmer.user"})
    Optional<SupplierOrder> findByPublicId(UUID publicId);

    List<SupplierOrder> findByOrderIdOrderById(Long orderId);

    @EntityGraph(attributePaths = {"order", "order.buyer", "farmer"})
    Page<SupplierOrder> findByFarmerId(Long farmerId, Pageable pageable);

    @EntityGraph(attributePaths = {"order", "order.buyer", "farmer"})
    Page<SupplierOrder> findByFarmerIdAndStatus(Long farmerId, SupplierOrderStatus status, Pageable pageable);

    boolean existsByOrderId(Long orderId);

    long countByFarmerId(Long farmerId);

    long countByFarmerIdAndStatus(Long farmerId, SupplierOrderStatus status);

    long countByStatus(SupplierOrderStatus status);

    @Query("""
            select coalesce(sum(s.subtotal), 0) from SupplierOrder s
            where s.farmer.id = :farmerId and s.status = :status
            """)
    BigDecimal sumSubtotalByFarmerAndStatus(@Param("farmerId") Long farmerId,
                                            @Param("status") SupplierOrderStatus status);

    @Query("""
            select s from SupplierOrder s join s.order o
            where o.placedAt >= :from and o.placedAt < :to
            """)
    List<SupplierOrder> findInPeriod(@Param("from") Instant from, @Param("to") Instant to);
}
