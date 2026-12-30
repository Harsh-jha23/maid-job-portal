package ai.saathi.portal.security;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
public class DemoNoDeliveryOtpProvider implements OtpProvider {
    @Override
    public void sendOtp(UUID challengeId, String phoneNumber, String code) {
        throw new IllegalStateException("OTP delivery is disabled in the public demo.");
    }
}
