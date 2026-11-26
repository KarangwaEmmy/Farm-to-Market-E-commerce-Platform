package com.farmtomarket.cart.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmtomarket.cart.entity.ShoppingCart;

public interface ShoppingCartRepository extends JpaRepository<ShoppingCart, Long> {

    Optional<ShoppingCart> findByBuyerId(Long buyerId);

    @EntityGraph(attributePaths = {"items", "items.listing", "items.listing.product",
            "items.listing.unit", "items.listing.farm", "items.listing.farmer"})
    @Query("select distinct c from ShoppingCart c where c.buyer.id = :buyerId")
    Optional<ShoppingCart> findForBuyer(@Param("buyerId") Long buyerId);
}
