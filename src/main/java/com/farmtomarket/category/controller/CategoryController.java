package com.farmtomarket.category.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.category.dto.CategoryRequest;
import com.farmtomarket.category.dto.CategoryResponse;
import com.farmtomarket.category.service.CategoryService;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Categories", description = "Hierarchical product categories")
@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;
    private final CurrentUser currentUser;

    @Operation(summary = "List categories, optionally filtered by parent")
    @GetMapping
    public ApiResponse<List<CategoryResponse>> list(@RequestParam(required = false) UUID parentId) {
        return ApiResponse.ok("Categories retrieved successfully", categoryService.list(parentId));
    }

    @Operation(summary = "Get the full category tree")
    @GetMapping("/tree")
    public ApiResponse<List<CategoryResponse>> tree() {
        return ApiResponse.ok("Category tree retrieved successfully", categoryService.tree());
    }

    @Operation(summary = "Get a category with its direct children")
    @GetMapping("/{id}")
    public ApiResponse<CategoryResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok("Category retrieved successfully", categoryService.get(id));
    }

    @Operation(summary = "Create a category (administrator)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CATEGORY_MANAGE')")
    public ApiResponse<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        return ApiResponse.created("Category created successfully",
                categoryService.create(currentUser.id(), request));
    }

    @Operation(summary = "Update a category (administrator)")
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CATEGORY_MANAGE')")
    public ApiResponse<CategoryResponse> update(@PathVariable UUID id,
                                                @Valid @RequestBody CategoryRequest request) {
        return ApiResponse.ok("Category updated successfully",
                categoryService.update(currentUser.id(), id, request));
    }

    @Operation(summary = "Delete an empty category (administrator)")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('CATEGORY_MANAGE')")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        categoryService.delete(currentUser.id(), id);
        return ApiResponse.success("Category deleted successfully");
    }
}
