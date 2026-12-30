package com.smartinventory.audit.web;

import java.time.LocalDateTime;

public record AuditEventResponse(
        long id,
        Long actorUserId,
        String actorUsername,
        String action,
        String entityType,
        Long entityId,
        LocalDateTime createdAt,
        String ipAddress,
        String detail
) {
}