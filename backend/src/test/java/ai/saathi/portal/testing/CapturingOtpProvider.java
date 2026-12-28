package ai.saathi.portal.testing;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import ai.saathi.portal.security.OtpProvider;

@Component
@Profile("test")
public class CapturingOtpProvider implements OtpProvider {
    private final ConcurrentMap<UUID, String> sentCodes = new ConcurrentHashMap<>();

    @Override
    public void sendOtp(UUID challengeId, String phoneNumber, String code) {
        sentCodes.put(challengeId, code);
    }

    public String codeFor(UUID challengeId) {
        return sentCodes.get(challengeId);
    }
}
