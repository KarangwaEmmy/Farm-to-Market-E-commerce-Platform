package com.farmtomarket.farm.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.farm.entity.FarmCrop;

public interface FarmCropRepository extends JpaRepository<FarmCrop, Long> {

    List<FarmCrop> findByFarmIdOrderByCreatedAtDesc(Long farmId);

    Optional<FarmCrop> findByPublicIdAndFarmId(UUID publicId, Long farmId);

    long countByFarmId(Long farmId);
}
