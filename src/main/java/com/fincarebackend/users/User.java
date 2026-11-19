package com.fincarebackend.users;

import lombok.With;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;

@With
public record User(
        Long id,
        String email,
        String passwordHash,
        String firstName,
        String lastName,
        Role role,
        Status status,
        Instant createdAt
) {

    public User(Long id, String email, String passwordHash, String firstName,
                String lastName, Role role, Status status) {
        this(id, email, passwordHash, firstName, lastName, role, status, Instant.now());
    }

    public enum Role {
        CUSTOMER,
        ADMIN
    }

    public enum Status {
        ACTIVE,
        SUSPENDED,
        PENDING
    }

    public static User fromResultSet(ResultSet resultSet, String prefix) throws SQLException {
        Long id = resultSet.getLong(prefix + "id");

        if (resultSet.wasNull())
            return null;

        return new User(
                id,
                resultSet.getString(prefix + "email"),
                resultSet.getString(prefix + "password_hash"),
                resultSet.getString(prefix + "first_name"),
                resultSet.getString(prefix + "last_name"),
                Role.valueOf(resultSet.getString(prefix + "role")),
                Status.valueOf(resultSet.getString(prefix + "status")),
                resultSet.getTimestamp(prefix + "created_at").toInstant()
        );
    }
}
