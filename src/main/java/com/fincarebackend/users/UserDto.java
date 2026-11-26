package com.fincarebackend.users;

import java.time.Instant;
import java.util.List;

public final class UserDto {

    private UserDto() {
    }

    public record RegisterRequest(
            String email,
            String password,
            String firstName,
            String lastName
    ) {
        public RegisterRequest {
            if (firstName == null || firstName.isBlank())
                throw new IllegalArgumentException("First name is required");

            if (lastName == null || lastName.isBlank())
                throw new IllegalArgumentException("Last name is required");

            if (email == null || email.isBlank() || !email.contains("@"))
                throw new IllegalArgumentException("Valid email is required");

            if (password == null || password.length() < 8 || password.isBlank())
                throw new IllegalArgumentException("Password must be at least 8 characters long");
        }
    }

    public record LoginRequest(
            String email,
            String password
    ) {
        public LoginRequest {
            if (email == null || email.isBlank() || !email.contains("@"))
                throw new IllegalArgumentException("Valid email is required");

            if (password == null || password.length() < 8 || password.isBlank())
                throw new IllegalArgumentException("Password must be at least 8 characters long");
        }
    }

    public record UpdateRequest(
       String email,
       String password,
       String firstName,
       String lastName,
       String role,
       String status
    ) {}

    public record UserResponse(
            Long id,
            String email,
            String firstName,
            String lastName,
            String role,
            String status
    ) {
    }

    public record AdminUserResponse(
            Long id,
            String email,
            String firstName,
            String lastName,
            String role,
            String status,
            Instant createdAt
    ) {
    }

    public record AuthResponse(String token, UserResponse user) {
    }
}
