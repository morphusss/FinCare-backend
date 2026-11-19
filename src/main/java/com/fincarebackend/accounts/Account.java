package com.fincarebackend.accounts;

import lombok.With;

import java.math.BigDecimal;
import java.time.Instant;

@With
public record Account(
        Long id,
        Long userId,
        String accountNumber,
        Currency currency,
        BigDecimal balance,
        Status status,
        Instant createdAt
) {

    public Account(Long id, Long userId, String accountNumber, Currency currency,
                   BigDecimal balance, Status status) {
        this(id, userId, accountNumber, currency, balance, status, Instant.now());
    }

    public enum Currency {
        EUR,
        USD,
        UAH
    }

    public enum Status {
        ACTIVE,
        FROZEN,
        CLOSED,
        PENDING
    }
}
