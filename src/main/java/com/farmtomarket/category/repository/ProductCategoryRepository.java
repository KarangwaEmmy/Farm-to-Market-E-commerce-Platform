package com.farmtomarket.category.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.category.entity.ProductCategory;

public interface ProductCategoryRepository extends JpaRepository<ProductCategory, Long> {

    List<ProductCategory> findByParentIsNullOrderByNameAsc();

    List<ProductCategory> findByParentIdOrderByNameAsc(Long parentId);

    Optional<ProductCategory> findByPublicId(UUID publicId);

    long countByParentId(Long parentId);

    boolean existsByNameIgnoreCaseAndParentId(String name, Long parentId);
}
