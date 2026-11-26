package com.fincarebackend.accounts;

import java.math.BigDecimal;
import java.time.Instant;

public final class AccountDto {

    private AccountDto() {}

    public record CreateAccountRequest(
        Account.Currency currency
    ) {
        public CreateAccountRequest {
            if (currency == null)
                throw new IllegalArgumentException("Currency is required");
        }
    }

    public record AccountResponse(
            Long id,
            Long userId,
            String accountNumber,
            String currency,
            BigDecimal balance,
            String status
    ) {
    }

    public record AdminAccountResponse(
       Long id,
       Long userId,
       String accountNumber,
       String currency,
       BigDecimal balance,
       String status,
       Instant createdAt
    ) {}
}
