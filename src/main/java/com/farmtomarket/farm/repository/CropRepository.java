package com.farmtomarket.farm.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.farm.entity.Crop;

public interface CropRepository extends JpaRepository<Crop, Long> {

    List<Crop> findAllByOrderByNameAsc();

    Optional<Crop> findByPublicId(UUID publicId);
}
