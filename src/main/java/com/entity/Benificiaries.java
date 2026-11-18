package com.entity;

import java.time.Instant;

public record Benificiaries(
        Long id,
        Long userId,
        Long recipientId,
        String nickname,
        Instant createdAt
) {

    public Benificiaries(Long id, Long userId, Long recipientId, String nickname) {
        this(id, userId, recipientId, nickname, Instant.now());
    }
}
