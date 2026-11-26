package com.farmtomarket.user.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.user.entity.UserAddress;

public interface UserAddressRepository extends JpaRepository<UserAddress, Long> {

    List<UserAddress> findByUserIdOrderByDefaultAddressDescCreatedAtDesc(Long userId);

    Optional<UserAddress> findByPublicIdAndUserId(UUID publicId, Long userId);

    long countByUserId(Long userId);
}
