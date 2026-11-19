package com.fincarebackend.transfers;

import lombok.With;

import java.math.BigDecimal;
import java.time.Instant;

@With
public record Transfer(
        Long id,
        Type type,
        Long senderId,
        Long recipientId,
        BigDecimal sourceAmount,
        BigDecimal destinationAmount,
        BigDecimal exchangeRate,
        Status status,
        String referenceMessage,
        Instant createdAt
) {

    public Transfer(Long id, Type type, Long senderId, Long recipientId, BigDecimal sourceAmount,
                    BigDecimal destinationAmount, BigDecimal exchangeRate,
                    Status status, String referenceMessage) {
        this(id, type, senderId, recipientId, sourceAmount, destinationAmount,
                exchangeRate, status, referenceMessage, Instant.now());
    }

    public enum Type {
        DEPOSIT,
        TRANSFER
    }

    public enum Status {
        COMPLETED,
        FAILED,
        PENDING
    }
}
