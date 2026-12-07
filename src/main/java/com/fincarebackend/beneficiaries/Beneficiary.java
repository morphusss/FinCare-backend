package com.fincarebackend.beneficiaries;

import lombok.With;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;

@With
public record Beneficiary(
        Long id,
        Long userId,
        Long recipientId,
        String nickname,
        Instant createdAt
) {
    public Beneficiary withNickname(String newNickname) {
        return new Beneficiary(id, userId, recipientId, newNickname, createdAt);
    }


    public Beneficiary(Long id, Long userId, Long recipientId, String nickname) {
        this(id, userId, recipientId, nickname, Instant.now());
    }

    public static Beneficiary fromResultSet(ResultSet resultSet, String prefix) throws SQLException {
        Long id = resultSet.getLong(prefix + "id");

        if (resultSet.wasNull())
            return null;

        return new Beneficiary(
                id,
                resultSet.getLong(prefix + "user_id"),
                resultSet.getLong(prefix + "recipient_account_id"),
                resultSet.getString(prefix + "nickname"),
                resultSet.getTimestamp(prefix + "created_at").toInstant()
        );
    }
}
