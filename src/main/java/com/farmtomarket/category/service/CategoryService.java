package com.farmtomarket.category.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.audit.service.AuditService;
import com.farmtomarket.category.dto.CategoryRequest;
import com.farmtomarket.category.dto.CategoryResponse;
import com.farmtomarket.category.entity.ProductCategory;
import com.farmtomarket.category.repository.ProductCategoryRepository;
import com.farmtomarket.common.exception.BadRequestException;
import com.farmtomarket.common.exception.ConflictException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.product.repository.ProductRepository;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final ProductCategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<CategoryResponse> tree() {
        return categoryRepository.findByParentIsNullOrderByNameAsc().stream()
                .map(this::toTreeResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(UUID parentId) {
        List<ProductCategory> categories = parentId == null
                ? categoryRepository.findByParentIsNullOrderByNameAsc()
                : categoryRepository.findByParentIdOrderByNameAsc(load(parentId).getId());
        return categories.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse get(UUID publicId) {
        return toResponse(load(publicId));
    }

    @Transactional
    public CategoryResponse create(Long adminId, CategoryRequest request) {
        ProductCategory parent = resolveParent(request.parentId());
        ensureUniqueName(request.name().trim(), parent, null);
        ProductCategory category = new ProductCategory();
        category.setName(request.name().trim());
        category.setDescription(request.description());
        category.setActive(request.active() == null || request.active());
        category.setParent(parent);
        categoryRepository.save(category);
        auditService.log(adminId, "CATEGORY_CREATE", "ProductCategory", category.getPublicId().toString(),
                "Category created: " + category.getName());
        return toResponse(category);
    }

    @Transactional
    public CategoryResponse update(Long adminId, UUID publicId, CategoryRequest request) {
        ProductCategory category = load(publicId);
        ProductCategory parent = resolveParent(request.parentId());
        if (parent != null) {
            ensureNotDescendant(category, parent);
        }
        ensureUniqueName(request.name().trim(), parent, category.getId());
        category.setName(request.name().trim());
        category.setDescription(request.description());
        category.setActive(request.active() == null || request.active());
        category.setParent(parent);
        categoryRepository.save(category);
        auditService.log(adminId, "CATEGORY_UPDATE", "ProductCategory", category.getPublicId().toString(),
                "Category updated: " + category.getName());
        return toResponse(category);
    }

    @Transactional
    public void delete(Long adminId, UUID publicId) {
        ProductCategory category = load(publicId);
        if (categoryRepository.countByParentId(category.getId()) > 0) {
            throw new ConflictException("This category has sub-categories and cannot be deleted.");
        }
        if (productRepository.existsByCategoryId(category.getId())) {
            throw new ConflictException("This category has products and cannot be deleted.");
        }
        categoryRepository.delete(category);
        auditService.log(adminId, "CATEGORY_DELETE", "ProductCategory", publicId.toString(),
                "Category deleted: " + category.getName());
    }

    @Transactional(readOnly = true)
    public List<Long> descendantIds(UUID publicId) {
        ProductCategory root = load(publicId);
        List<Long> ids = new java.util.ArrayList<>();
        Set<Long> visited = new HashSet<>();
        collectIds(root, ids, visited);
        return ids;
    }

    private void collectIds(ProductCategory category, List<Long> ids, Set<Long> visited) {
        if (!visited.add(category.getId())) {
            return;
        }
        ids.add(category.getId());
        for (ProductCategory child : categoryRepository.findByParentIdOrderByNameAsc(category.getId())) {
            collectIds(child, ids, visited);
        }
    }

    private void ensureNotDescendant(ProductCategory category, ProductCategory candidateParent) {
        ProductCategory cursor = candidateParent;
        while (cursor != null) {
            if (cursor.getId().equals(category.getId())) {
                throw new BadRequestException("A category cannot be its own ancestor.");
            }
            cursor = cursor.getParent();
        }
    }

    private void ensureUniqueName(String name, ProductCategory parent, Long excludedId) {
        List<ProductCategory> siblings = parent == null
                ? categoryRepository.findByParentIsNullOrderByNameAsc()
                : categoryRepository.findByParentIdOrderByNameAsc(parent.getId());
        boolean duplicate = siblings.stream()
                .anyMatch(sibling -> sibling.getName().equalsIgnoreCase(name)
                        && (excludedId == null || !sibling.getId().equals(excludedId)));
        if (duplicate) {
            throw new ConflictException("A sibling category named '" + name + "' already exists.");
        }
    }

    private ProductCategory resolveParent(UUID parentPublicId) {
        if (parentPublicId == null) {
            return null;
        }
        return load(parentPublicId);
    }

    private ProductCategory load(UUID publicId) {
        return categoryRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found."));
    }

    private CategoryResponse toTreeResponse(ProductCategory category) {
        List<CategoryResponse> children = categoryRepository.findByParentIdOrderByNameAsc(category.getId())
                .stream().map(this::toTreeResponse).toList();
        return new CategoryResponse(category.getPublicId(), category.getName(), category.getDescription(),
                category.isActive(), category.getParent() == null ? null : category.getParent().getPublicId(),
                children);
    }

    private CategoryResponse toResponse(ProductCategory category) {
        List<CategoryResponse> children = categoryRepository.findByParentIdOrderByNameAsc(category.getId())
                .stream()
                .map(child -> new CategoryResponse(child.getPublicId(), child.getName(),
                        child.getDescription(), child.isActive(), category.getPublicId(), List.of()))
                .toList();
        return new CategoryResponse(category.getPublicId(), category.getName(), category.getDescription(),
                category.isActive(), category.getParent() == null ? null : category.getParent().getPublicId(),
                children);
    }
}
