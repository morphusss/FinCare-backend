package com.fincarebackend.audits;

import lombok.With;

import java.sql.ResultSet;
import java.sql.SQLException;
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

    public static Audit fromResultSet(ResultSet resultSet, String prefix) throws SQLException {
        Long id = resultSet.getLong(prefix + "id");

        if (resultSet.wasNull())
            return null;

        return new Audit(
                id,
                resultSet.getObject(prefix + "user_id", Long.class),
                resultSet.getString(prefix + "action"),
                resultSet.getString(prefix + "entity_type"),
                resultSet.getLong(prefix + "entity_id"),
                resultSet.getString(prefix + "description"),
                resultSet.getTimestamp(prefix + "created_at").toInstant()
        );
    }
}
