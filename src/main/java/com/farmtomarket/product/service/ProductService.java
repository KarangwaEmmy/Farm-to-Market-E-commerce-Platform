package com.farmtomarket.product.service;

import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.farmtomarket.audit.service.AuditService;
import com.farmtomarket.category.entity.ProductCategory;
import com.farmtomarket.category.repository.ProductCategoryRepository;
import com.farmtomarket.category.service.CategoryService;
import com.farmtomarket.common.exception.ConflictException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.listing.repository.ProductListingRepository;
import com.farmtomarket.product.dto.ProductRequest;
import com.farmtomarket.product.dto.ProductResponse;
import com.farmtomarket.product.entity.MeasurementUnit;
import com.farmtomarket.product.entity.Product;
import com.farmtomarket.product.entity.ProductGrade;
import com.farmtomarket.product.repository.MeasurementUnitRepository;
import com.farmtomarket.product.repository.ProductGradeRepository;
import com.farmtomarket.product.repository.ProductRepository;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final MeasurementUnitRepository unitRepository;
    private final ProductGradeRepository gradeRepository;
    private final ProductListingRepository listingRepository;
    private final CategoryService categoryService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(String query, UUID categoryId, Boolean active,
                                                int page, int size) {
        boolean categoryFilter = categoryId != null;
        List<Long> categoryIds = categoryFilter ? categoryService.descendantIds(categoryId) : List.of();
        String q = StringUtils.hasText(query) ? "%" + query.trim().toLowerCase() + "%" : null;
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size),
                Sort.by(Sort.Direction.ASC, "name"));
        Page<Product> products = productRepository.search(q, categoryFilter, categoryIds, active, pageable);
        return PageResponse.from(products, this::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(UUID publicId) {
        return toResponse(load(publicId));
    }

    @Transactional
    public ProductResponse create(Long adminId, ProductRequest request) {
        if (productRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ConflictException("A product named '" + request.name().trim() + "' already exists.");
        }
        Product product = new Product();
        apply(product, request);
        productRepository.save(product);
        auditService.log(adminId, "PRODUCT_CREATE", "Product", product.getPublicId().toString(),
                "Product created: " + product.getName());
        return toResponse(product);
    }

    @Transactional
    public ProductResponse update(Long adminId, UUID publicId, ProductRequest request) {
        Product product = load(publicId);
        if (!product.getName().equalsIgnoreCase(request.name().trim())
                && productRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ConflictException("A product named '" + request.name().trim() + "' already exists.");
        }
        apply(product, request);
        productRepository.save(product);
        auditService.log(adminId, "PRODUCT_UPDATE", "Product", product.getPublicId().toString(),
                "Product updated: " + product.getName());
        return toResponse(product);
    }

    @Transactional
    public void delete(Long adminId, UUID publicId) {
        Product product = load(publicId);
        if (listingRepository.existsByProductId(product.getId())) {
            throw new ConflictException("This product is used by listings and cannot be deleted.");
        }
        productRepository.delete(product);
        auditService.log(adminId, "PRODUCT_DELETE", "Product", publicId.toString(),
                "Product deleted: " + product.getName());
    }

    private void apply(Product product, ProductRequest request) {
        ProductCategory category = categoryRepository.findByPublicId(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found."));
        MeasurementUnit unit = unitRepository.findById(request.defaultUnitId())
                .orElseThrow(() -> new ResourceNotFoundException("Measurement unit not found."));
        ProductGrade grade = gradeRepository.findById(request.gradeId())
                .orElseThrow(() -> new ResourceNotFoundException("Product grade not found."));
        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setCategory(category);
        product.setDefaultUnit(unit);
        product.setGrade(grade);
        product.setOrganic(Boolean.TRUE.equals(request.organic()));
        product.setActive(request.active() == null || request.active());
    }

    private Product load(UUID publicId) {
        return productRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found."));
    }

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getPublicId(),
                product.getName(),
                product.getDescription(),
                product.getCategory().getPublicId(),
                product.getCategory().getName(),
                product.getDefaultUnit().getId(),
                product.getDefaultUnit().getCode(),
                product.getDefaultUnit().getLabel(),
                product.getGrade().getId(),
                product.getGrade().getCode(),
                product.getGrade().getLabel(),
                product.isOrganic(),
                product.isActive(),
                product.getCreatedAt());
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }
}
