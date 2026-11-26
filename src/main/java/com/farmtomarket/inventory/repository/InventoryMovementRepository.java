package com.farmtomarket.inventory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmtomarket.inventory.entity.InventoryMovement;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {

    @EntityGraph(attributePaths = {"listing", "listing.product", "listing.unit", "createdBy"})
    @Query("""
            select m from InventoryMovement m
            where (:farmerId is null or m.listing.farmer.id = :farmerId)
              and (:listingId is null or m.listing.id = :listingId)
            order by m.createdAt desc
            """)
    Page<InventoryMovement> search(@Param("farmerId") Long farmerId,
                                   @Param("listingId") Long listingId,
                                   Pageable pageable);

    void deleteByListingId(Long listingId);
}
