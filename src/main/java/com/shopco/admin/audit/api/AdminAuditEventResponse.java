package com.shopco.admin.audit.api;

import java.time.Instant;
import java.util.UUID;

public record AdminAuditEventResponse(

        UUID id,

        String actorEmail,

        String action,

        String resourceType,

        String resourceId,

        String details,

        String requestId,

        Instant createdAt

) {
}