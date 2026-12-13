package com.fincarebackend.beneficiaries;

import java.time.Instant;

public final class BeneficiaryDto {

    private BeneficiaryDto() {
    }

    public record CreateBeneficiaryRequest(
            String accountNumber,
            String nickname
    ) {
        public CreateBeneficiaryRequest {
            if (accountNumber == null || accountNumber.isBlank())
                throw new IllegalArgumentException("Target account number is required");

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
