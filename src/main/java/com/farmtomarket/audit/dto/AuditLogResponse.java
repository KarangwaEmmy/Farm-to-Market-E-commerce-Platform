package com.farmtomarket.audit.dto;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        String action,
        String entityType,
        String entityId,
        String details,
        String actorEmail,
        Instant createdAt
) {
}
