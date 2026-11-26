package com.farmtomarket.product.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmtomarket.product.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @EntityGraph(attributePaths = {"category", "defaultUnit", "grade"})
    Optional<Product> findByPublicId(UUID publicId);

    boolean existsByNameIgnoreCase(String name);

    Optional<Product> findByNameIgnoreCase(String name);

    boolean existsByCategoryId(Long categoryId);

    long countByActiveTrue();

    @EntityGraph(attributePaths = {"category", "defaultUnit", "grade"})
    @Query("""
            select p from Product p
            where (:q is null or lower(p.name) like :q or lower(p.description) like :q)
              and (:categoryFilter = false or p.category.id in :categoryIds)
              and (:active is null or p.active = :active)
            """)
    Page<Product> search(@Param("q") String q,
                         @Param("categoryFilter") boolean categoryFilter,
                         @Param("categoryIds") List<Long> categoryIds,
                         @Param("active") Boolean active,
                         Pageable pageable);
}
