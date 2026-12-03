package com.fincarebackend.transfers;

import lombok.With;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;

@With
public record Transfer(
        Long id,
        Type type,
        Long senderAccountId,
        Long recipientAccountId,
        BigDecimal sourceAmount,
        BigDecimal destinationAmount,
        BigDecimal exchangeRate,
        Status status,
        String failureMessage,
        String referenceMessage,
        Instant createdAt
) {

    public Transfer(Long id, Type type, Long senderAccountId, Long recipientAccountId, BigDecimal sourceAmount,
                    BigDecimal destinationAmount, BigDecimal exchangeRate,
                    Status status, String referenceMessage) {
        this(id, type, senderAccountId, recipientAccountId, sourceAmount, destinationAmount,
                exchangeRate, status, null, referenceMessage, Instant.now());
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

    public static Transfer fromResultSet(ResultSet resultSet, String prefix) throws SQLException {
        Long id = resultSet.getLong(prefix + "id");

        if (resultSet.wasNull())
            return null;

        return new Transfer(
          id,
          Type.valueOf(resultSet.getString(prefix + "type")),
          resultSet.getLong(prefix + "sender_account_id"),
          resultSet.getLong(prefix + "recipient_account_id"),
          resultSet.getBigDecimal(prefix + "source_amount"),
          resultSet.getBigDecimal(prefix + "destination_amount"),
          resultSet.getBigDecimal(prefix + "applied_exchange_rate"),
          Status.valueOf(resultSet.getString(prefix + "status")),
          resultSet.getString(prefix + "failure_message"),
          resultSet.getString(prefix + "reference_message"),
          resultSet.getTimestamp(prefix + "created_at").toInstant()
        );
    }
}
