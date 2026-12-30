package ai.saathi.portal.security;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
public class DevFakeOtpProvider implements DevelopmentOtpProvider {
    private record Code(String value, Instant expiresAt) {
    }

    private final Map<UUID, Code> codes = new ConcurrentHashMap<>();

    @Override
    public void sendOtp(UUID challengeId, String phoneNumber, String code) {
        Instant expiresAt = Instant.now().plusSeconds(5 * 60);
        codes.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(Instant.now()));
        codes.put(challengeId, new Code(code, expiresAt));
    }

    @Override
    public String codeFor(UUID challengeId) {
        Code code = codes.get(challengeId);
        if (code == null || !code.expiresAt().isAfter(Instant.now())) {
            codes.remove(challengeId);
            return null;
        }
        return code.value();
    }
}
