package com.farmtomarket.inventory.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmtomarket.inventory.entity.Inventory;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByListingId(Long listingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventory i where i.listing.id = :listingId")
    Optional<Inventory> findByListingIdForUpdate(@Param("listingId") Long listingId);

    @Query("""
            select i from Inventory i
            join fetch i.listing l
            join fetch l.product p
            join fetch l.unit u
            join fetch l.farmer f
            where l.farmer.id = :farmerId
            order by i.updatedAt desc
            """)
    List<Inventory> findByFarmerId(@Param("farmerId") Long farmerId);

    @Query("""
            select i from Inventory i
            join fetch i.listing l
            join fetch l.product p
            join fetch l.unit u
            join fetch l.farmer f
            where (:farmerId is null or l.farmer.id = :farmerId)
              and (i.quantityOnHand - i.quantityReserved) <= i.lowStockThreshold
            order by (i.quantityOnHand - i.quantityReserved) asc
            """)
    List<Inventory> findLowStock(@Param("farmerId") Long farmerId);

    @Query("""
            select coalesce(sum(i.quantityOnHand * l.basePrice), 0)
            from Inventory i join i.listing l
            where (:farmerId is null or l.farmer.id = :farmerId)
            """)
    BigDecimal sumStockValue(@Param("farmerId") Long farmerId);
}
