package ai.saathi.portal.security;

import java.util.UUID;

public interface DevelopmentOtpProvider extends OtpProvider {
    String codeFor(UUID challengeId);
}
