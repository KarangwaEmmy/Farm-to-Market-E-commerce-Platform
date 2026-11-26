package com.farmtomarket.buyer.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.buyer.entity.BuyerProfile;

public interface BuyerProfileRepository extends JpaRepository<BuyerProfile, Long> {

    Optional<BuyerProfile> findByUserId(Long userId);

    Optional<BuyerProfile> findByPublicId(UUID publicId);

    java.util.List<BuyerProfile> findByUserIdIn(java.util.Collection<Long> userIds);
}
