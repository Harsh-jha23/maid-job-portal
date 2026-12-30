package ai.saathi.portal.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.dto.DemoAccountRequest;
import ai.saathi.portal.dto.DemoAccountResponse;
import ai.saathi.portal.entity.EmployerProfile;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.entity.WorkerProfile;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.RateLimitExceededException;
import ai.saathi.portal.repository.EmployerProfileRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.WorkerProfileRepository;
import ai.saathi.portal.security.PasswordPolicy;

@Service
@Profile("demo")
public class DemoAccountService {
    private static final long MAX_ACCOUNTS_PER_ROLE = 25;
    private static final LocalDate SYNTHETIC_DATE_OF_BIRTH = LocalDate.of(1990, 1, 1);
    private static final BigDecimal SYNTHETIC_SALARY_MIN = new BigDecimal("16000.00");
    private static final BigDecimal SYNTHETIC_SALARY_MAX = new BigDecimal("22000.00");

    private final UserAccountRepository userAccounts;
    private final WorkerProfileRepository workerProfiles;
    private final EmployerProfileRepository employerProfiles;
    private final PasswordEncoder passwordEncoder;

    public DemoAccountService(
            UserAccountRepository userAccounts,
            WorkerProfileRepository workerProfiles,
            EmployerProfileRepository employerProfiles,
            PasswordEncoder passwordEncoder) {
        this.userAccounts = userAccounts;
        this.workerProfiles = workerProfiles;
        this.employerProfiles = employerProfiles;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public synchronized DemoAccountResponse create(DemoAccountRequest request) {
        UserRole role = request.role();
        if (role != UserRole.WORKER && role != UserRole.EMPLOYER) {
            throw new InvalidRequestException("Only worker and employer demo accounts can be created.");
        }
        PasswordPolicy.validateBcryptInput(request.password());
        if (userAccounts.countByRole(role) >= MAX_ACCOUNTS_PER_ROLE) {
            throw new RateLimitExceededException(
                    "This demo has reached its temporary account limit. Accounts reset when the service restarts.");
        }

        String loginId = nextLoginId();
        String suffix = loginId.substring(loginId.length() - 4);
        String displayName = role == UserRole.WORKER
                ? "Demo Worker " + suffix
                : "Demo Household " + suffix;
        UserAccount account = userAccounts.save(UserAccount.registered(
                loginId,
                passwordEncoder.encode(request.password()),
                role));

        if (role == UserRole.WORKER) {
            workerProfiles.save(WorkerProfile.create(
                    account,
                    displayName,
                    SYNTHETIC_DATE_OF_BIRTH,
                    "Bengaluru",
                    "Indiranagar",
                    SYNTHETIC_SALARY_MIN,
                    SYNTHETIC_SALARY_MAX,
                    "Synthetic profile created for a public product demonstration."));
        } else {
            employerProfiles.save(EmployerProfile.create(
                    account,
                    displayName,
                    "Synthetic employer profile created for a public product demonstration.",
                    "Bengaluru",
                    "Indiranagar"));
        }

        return new DemoAccountResponse(loginId, role, displayName);
    }

    private String nextLoginId() {
        for (int attempt = 0; attempt < 20; attempt++) {
            // +1-202-555-0100 through 0199 is reserved for fiction; these are login IDs, not contacts.
            String loginId = "+120255501" + String.format(
                    Locale.ROOT,
                    "%02d",
                    ThreadLocalRandom.current().nextInt(100));
            if (!userAccounts.existsByPhoneNumber(loginId)) {
                return loginId;
            }
        }
        throw new ConflictException("A demo account could not be created. Please try again.");
    }
}
