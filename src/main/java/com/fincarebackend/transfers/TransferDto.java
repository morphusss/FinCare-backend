package com.fincarebackend.transfers;

import java.math.BigDecimal;
import java.time.Instant;

public final class TransferDto {

    private TransferDto() {}

    public record TransferRequest(
       Long senderAccountId,
       Long recipientAccountId,
       BigDecimal sourceAmount,
       BigDecimal exchangeRate,
       String referenceMessage
    ) {
        public TransferRequest {
            if (senderAccountId == null || senderAccountId.equals(0L))
                throw new IllegalArgumentException("Valid sender account ID is required");

            if (recipientAccountId == null || recipientAccountId.equals(0L))
                throw new IllegalArgumentException("Valid recipient account ID is required");

            if (sourceAmount == null || sourceAmount.equals(BigDecimal.ZERO))
                throw new IllegalArgumentException("Valid source amount is required");

            if (exchangeRate == null || exchangeRate.equals(BigDecimal.ZERO))
                throw new IllegalArgumentException("Valid exchange rate is required");
        }
    }

    public record DepositRequest(
            Long recipientAccountId,
            BigDecimal amount
    ) {
        public DepositRequest {
            if (recipientAccountId == null || recipientAccountId.equals(0L))
                throw new IllegalArgumentException("Valid recipient account ID is required");

            if (amount == null || amount.equals(BigDecimal.ZERO))
                throw new IllegalArgumentException("Valid amount is required");
        }
    }

    public record TransferResponse(
            Long id,
            String type,
            Long senderAccountId,
            Long recipientAccountId,
            BigDecimal sourceAmount,
            BigDecimal destinationAmount,
            BigDecimal exchangeRate,
            String status,
            String failureMessage,
            String referenceMessage,
            Instant createdAt
    ) {}
}
