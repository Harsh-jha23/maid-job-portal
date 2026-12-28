package ai.saathi.portal.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.security.PasswordPolicy;
import ai.saathi.portal.security.PhoneNumbers;

@Configuration
@Profile("dev")
public class DevAdminBootstrapConfiguration {
    @Bean
    @ConditionalOnProperty(name = "app.bootstrap-admin.enabled", havingValue = "true")
    ApplicationRunner bootstrapLocalAdmin(
            UserAccountRepository users,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap-admin.phone}") String phoneNumber,
            @Value("${app.bootstrap-admin.password}") String password) {
        return arguments -> {
            if (users.existsByRole(UserRole.ADMIN)) return;
            PasswordPolicy.validateBcryptInput(password);
            String normalizedPhone = PhoneNumbers.normalize(phoneNumber);
            if (users.existsByPhoneNumber(normalizedPhone)) {
                throw new ConflictException("The local administrator phone number belongs to another account.");
            }
            users.save(UserAccount.administrator(normalizedPhone, passwordEncoder.encode(password)));
        };
    }
}
