package com.fincarebackend.audits;

import lombok.With;

import java.time.Instant;

@With
public record Audit(
        Long id,
        Long userId,
        String action,
        String entityType,
        Long entityId,
        String description,
        Instant createdAt
) {

    public Audit(Long id, Long userId, String action, String entityType, Long entityId, String description) {
        this(id, userId, action, entityType, entityId, description, Instant.now());
    }
}
