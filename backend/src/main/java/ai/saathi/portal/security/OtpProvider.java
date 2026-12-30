package ai.saathi.portal.security;

import java.util.UUID;

public interface OtpProvider {
    void sendOtp(UUID challengeId, String phoneNumber, String code);
}
