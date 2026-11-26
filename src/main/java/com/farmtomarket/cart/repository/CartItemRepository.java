package com.farmtomarket.cart.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.cart.entity.CartItem;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    Optional<CartItem> findByPublicIdAndCartBuyerId(UUID publicId, Long buyerId);
}
