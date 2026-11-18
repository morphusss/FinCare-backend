package com.entity;

import lombok.With;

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
}
