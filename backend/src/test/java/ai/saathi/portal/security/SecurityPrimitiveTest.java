package ai.saathi.portal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SecurityPrimitiveTest {
    private final SecurityHashService hashService =
            new SecurityHashService("test-secret-that-is-long-enough-for-hmac-32-bytes");

    @Test
    void otpAndGrantHashesArePurposeSeparatedAndNotPlaintext() {
        String otpHash = hashService.hash("otp/WORKER_REGISTRATION", "+15551230001:123456");
        String grantHash = hashService.hash("verification-grant", "a-random-secret-grant");

        assertThat(otpHash).hasSize(64).doesNotContain("123456");
        assertThat(grantHash).hasSize(64).doesNotContain("a-random-secret-grant");
        assertThat(hashService.matches(otpHash, hashService.hash(
                "otp/WORKER_REGISTRATION", "+15551230001:123456"))).isTrue();
        assertThat(hashService.matches(otpHash, hashService.hash(
                "otp/PASSWORD_RECOVERY", "+15551230001:123456"))).isFalse();
    }

    @Test
    void bcryptPolicyRejectsInputsLongerThanBcryptByteLimit() {
        assertThatThrownBy(() -> PasswordPolicy.validateBcryptInput("é".repeat(37)))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void normalizesPhoneNumberWithoutChangingInternationalPrefix() {
        assertThat(PhoneNumbers.normalize("+91 (98765) 43210")).isEqualTo("+919876543210");
        assertThat(PhoneNumbers.normalize("98765-43210")).isEqualTo("9876543210");
    }
}
