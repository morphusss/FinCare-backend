package com.fincarebackend.audits;

import java.time.Instant;

public final class AuditDto {

    private AuditDto() {
    }

    public record AuditResponse(
            Long id,
            Long userId,
            String action,
            String entityType,
            Long entityId,
            String description,
            Instant createdAt
            ) {
    }
}
