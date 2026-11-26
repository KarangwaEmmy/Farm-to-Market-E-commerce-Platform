package com.farmtomarket.audit.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import com.farmtomarket.audit.entity.AuditLog;
import com.farmtomarket.audit.repository.AuditLogRepository;
import com.farmtomarket.user.repository.UserRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public void log(Long actorId, String action, String entityType, String entityId, String details) {
        AuditLog entry = new AuditLog();
        if (actorId != null) {
            entry.setActor(userRepository.getReferenceById(actorId));
        }
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details);
        auditLogRepository.save(entry);
        log.info("Audit: actor={} action={} entity={}:{}", actorId, action, entityType, entityId);
    }
}
