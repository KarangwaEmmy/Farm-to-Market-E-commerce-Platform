package com.farmtomarket.farmer.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import com.farmtomarket.common.enums.FarmerVerificationStatus;
import com.farmtomarket.farmer.entity.FarmerProfile;

public interface FarmerProfileRepository extends JpaRepository<FarmerProfile, Long> {

    Optional<FarmerProfile> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "approvedBy"})
    Optional<FarmerProfile> findByPublicId(UUID publicId);

    @EntityGraph(attributePaths = {"user"})
    @Query("select f from FarmerProfile f where f.publicId = :publicId")
    Optional<FarmerProfile> findDetailedByPublicId(@Param("publicId") UUID publicId);

    @EntityGraph(attributePaths = {"user"})
    Page<FarmerProfile> findByVerificationStatus(FarmerVerificationStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"user"})
    Page<FarmerProfile> findAllBy(Pageable pageable);

    long countByVerificationStatus(FarmerVerificationStatus status);

    boolean existsByUserId(Long userId);

    java.util.List<FarmerProfile> findByUserIdIn(java.util.Collection<Long> userIds);
}
