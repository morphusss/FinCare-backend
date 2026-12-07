package com.fincarebackend.beneficiaries;

import java.time.Instant;

public final class BeneficiaryDto {

    private BeneficiaryDto() {
    }

    public record CreateBeneficiaryRequest(
            Long targetAccountId,
            String nickname
    ) {
        public CreateBeneficiaryRequest {
            if (targetAccountId == null || targetAccountId.equals(0L))
                throw new IllegalArgumentException("Target account ID is required");

            if (nickname == null || nickname.isBlank())
                throw new IllegalArgumentException("Nickname is required");
        }
    }

    public record UpdateBeneficiaryRequest(
            String nickname
    ) {
        public UpdateBeneficiaryRequest {
            if (nickname == null || nickname.isBlank())
                throw new IllegalArgumentException("Nickname is required");
        }
    }

    public record BeneficiaryResponse(
            Long id,
            Long targetAccountId,
            String nickname,
            String currency,
            Instant createdAt
    ) {
    }
}
