package com.farmtomarket.product.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.product.entity.ProductGrade;

public interface ProductGradeRepository extends JpaRepository<ProductGrade, Long> {

    List<ProductGrade> findAllByOrderBySortOrderAsc();
}
