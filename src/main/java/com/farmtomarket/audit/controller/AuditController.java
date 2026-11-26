package com.farmtomarket.audit.controller;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.audit.dto.AuditLogResponse;
import com.farmtomarket.audit.entity.AuditLog;
import com.farmtomarket.audit.repository.AuditLogRepository;
import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.common.response.PageResponse;

@Tag(name = "Audit", description = "Platform audit trail")
@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiredArgsConstructor
public class AuditController {

    private final AuditLogRepository auditLogRepository;

    @Operation(summary = "Search audit log entries (administrator)")
    @GetMapping
    @PreAuthorize("hasAuthority('AUDIT_VIEW')")
    public ApiResponse<PageResponse<AuditLogResponse>> list(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<AuditLog> logs = auditLogRepository.search(action, entityType, pageable);
        return ApiResponse.ok("Audit log retrieved successfully", PageResponse.from(logs, this::toResponse));
    }

    private AuditLogResponse toResponse(AuditLog entry) {
        return new AuditLogResponse(entry.getId(), entry.getAction(), entry.getEntityType(),
                entry.getEntityId(), entry.getDetails(),
                entry.getActor() == null ? null : entry.getActor().getEmail(), entry.getCreatedAt());
    }
}
