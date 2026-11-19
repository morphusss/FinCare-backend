package com.fincarebackend.accounts;

import lombok.With;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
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

    public static Account fromResultSet(ResultSet resultSet, String prefix) throws SQLException {
        Long id = resultSet.getLong(prefix + "id");

        if (resultSet.wasNull())
            return null;

        return new Account(
                id,
                resultSet.getLong(prefix + "user_id"),
                resultSet.getString(prefix + "account_number"),
                Currency.valueOf(resultSet.getString(prefix + "currency")),
                resultSet.getBigDecimal(prefix + "balance"),
                Status.valueOf(resultSet.getString(prefix + "status")),
                resultSet.getTimestamp(prefix + "created_at").toInstant()
        );
    }
}
