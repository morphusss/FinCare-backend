package com.fincarebackend.beneficiaries;

import lombok.With;

import java.time.Instant;

@With
public record Beneficiary(
        Long id,
        Long userId,
        Long recipientId,
        String nickname,
        Instant createdAt
) {

    public Beneficiary(Long id, Long userId, Long recipientId, String nickname) {
        this(id, userId, recipientId, nickname, Instant.now());
    }
}
