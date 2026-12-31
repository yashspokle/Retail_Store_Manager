package com.ethnicretail.audit;

import com.ethnicretail.common.PageResponse;
import com.ethnicretail.security.SecurityUtils;
import com.ethnicretail.security.UserPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAuthAttempt(UUID storeId, UUID userId, String username, String action,
                                  boolean success, String ipAddress, String details) {
        AuditLog log = new AuditLog();
        log.setId(UUID.randomUUID());
        log.setStoreId(storeId);
        log.setUserId(userId);
        log.setUsername(username);
        log.setAction(action);
        log.setEntityType("AUTH");
        log.setEntityId(userId != null ? userId.toString() : username);
        log.setNewValues(details);
        log.setIpAddress(ipAddress);
        log.setSuccess(success);
        log.setCreatedAt(OffsetDateTime.now());
        auditLogRepository.save(log);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void log(String action, String entityType, String entityId, Object oldVal, Object newVal) {
        UUID storeId = null;
        UUID userId = null;
        String username = "SYSTEM";
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            storeId = principal.getStoreId();
            userId = principal.getUserId();
            username = principal.getUsername();
        }
        AuditLog log = new AuditLog();
        log.setId(UUID.randomUUID());
        log.setStoreId(storeId);
        log.setUserId(userId);
        log.setUsername(username);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setOldValues(toJson(oldVal));
        log.setNewValues(toJson(newVal));
        log.setSuccess(true);
        log.setCreatedAt(OffsetDateTime.now());
        auditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogDto> listLogs(String action, String entityType, int page, int size) {
        UUID storeId = SecurityUtils.currentStoreId();
        var pageable = PageRequest.of(page, Math.min(size, 100));
        var result = auditLogRepository.searchLogs(
                storeId,
                (action == null || action.isBlank()) ? null : action,
                (entityType == null || entityType.isBlank()) ? null : entityType,
                pageable
        ).map(AuditLogDto::from);
        return PageResponse.from(result);
    }

    private String toJson(Object value) {
        if (value == null) return null;
        if (value instanceof String s) return s;
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return String.valueOf(value);
        }
    }
}
