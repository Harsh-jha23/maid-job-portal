package ai.saathi.portal.dto;

import ai.saathi.portal.entity.UserRole;

public record DemoAccountResponse(
        String loginId,
        UserRole role,
        String displayName) {
}
