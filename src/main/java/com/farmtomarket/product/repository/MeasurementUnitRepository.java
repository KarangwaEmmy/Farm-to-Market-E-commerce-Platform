package com.farmtomarket.product.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.product.entity.MeasurementUnit;

public interface MeasurementUnitRepository extends JpaRepository<MeasurementUnit, Long> {

    List<MeasurementUnit> findAllByActiveTrueOrderByIdAsc();

    Optional<MeasurementUnit> findByCode(String code);
}
