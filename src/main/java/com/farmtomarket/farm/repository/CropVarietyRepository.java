package com.farmtomarket.farm.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.farm.entity.CropVariety;

public interface CropVarietyRepository extends JpaRepository<CropVariety, Long> {

    List<CropVariety> findByCropIdOrderByNameAsc(Long cropId);

    Optional<CropVariety> findByPublicId(UUID publicId);

    List<CropVariety> findAllByOrderByNameAsc();
}
