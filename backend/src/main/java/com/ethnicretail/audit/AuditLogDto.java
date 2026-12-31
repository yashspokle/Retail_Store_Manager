package com.ethnicretail.audit;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AuditLogDto(
        UUID id,
        UUID storeId,
        UUID userId,
        String username,
        String action,
        String entityType,
        String entityId,
        String oldValues,
        String newValues,
        String ipAddress,
        boolean success,
        OffsetDateTime createdAt
) {
    public static AuditLogDto from(AuditLog log) {
        return new AuditLogDto(
                log.getId(),
                log.getStoreId(),
                log.getUserId(),
                log.getUsername(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getOldValues(),
                log.getNewValues(),
                log.getIpAddress(),
                log.isSuccess(),
                log.getCreatedAt()
        );
    }
}
