package com.farmtomarket.farm.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmtomarket.farm.entity.Farm;

public interface FarmRepository extends JpaRepository<Farm, Long> {

    List<Farm> findByFarmerIdOrderByNameAsc(Long farmerId);

    Page<Farm> findByFarmerId(Long farmerId, Pageable pageable);

    @EntityGraph(attributePaths = {"farmer", "farmer.user"})
    Optional<Farm> findByPublicId(UUID publicId);

    boolean existsByFarmerIdAndNameIgnoreCase(Long farmerId, String name);

    long countByFarmerId(Long farmerId);

    @Query("select f from Farm f where f.publicId = :publicId and f.farmer.user.id = :userId")
    Optional<Farm> findByPublicIdAndFarmerUserId(@Param("publicId") UUID publicId,
                                                 @Param("userId") Long userId);
}
