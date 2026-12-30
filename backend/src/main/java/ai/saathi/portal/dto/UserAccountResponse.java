package ai.saathi.portal.dto;

import java.time.Instant;
import java.util.UUID;

import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.entity.UserRole;

public record UserAccountResponse(
        UUID id,
        String displayName,
        String maskedPhoneNumber,
        UserRole role,
        AccountStatus status,
        boolean phoneVerified,
        Instant createdAt,
        Instant updatedAt) {
}
