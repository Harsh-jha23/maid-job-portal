package ai.saathi.portal.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.dto.OtpChallengeRequest;
import ai.saathi.portal.dto.OtpChallengeResponse;
import ai.saathi.portal.dto.OtpVerificationResponse;
import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.entity.OtpChallenge;
import ai.saathi.portal.entity.OtpPurpose;
import ai.saathi.portal.entity.OtpVerificationGrant;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.exception.OtpRejectedException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.RateLimitExceededException;
import ai.saathi.portal.repository.OtpChallengeRepository;
import ai.saathi.portal.repository.OtpVerificationGrantRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.security.DevelopmentOtpProvider;
import ai.saathi.portal.security.OtpProvider;
import ai.saathi.portal.security.PhoneNumbers;
import ai.saathi.portal.security.SecurityHashService;

@Service
public class OtpService {
    private static final Logger LOGGER = LoggerFactory.getLogger(OtpService.class);
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration OTP_LIFETIME = Duration.ofMinutes(5);
    private static final Duration GRANT_LIFETIME = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    private final OtpChallengeRepository challengeRepository;
    private final OtpVerificationGrantRepository grantRepository;
    private final UserAccountRepository userAccountRepository;
    private final OtpProvider otpProvider;
    private final ObjectProvider<DevelopmentOtpProvider> developmentOtpProvider;
    private final RateLimitService rateLimitService;
    private final SecurityHashService hashService;
    private final boolean exposeDevelopmentCode;
    private final SecureRandom secureRandom = new SecureRandom();

    public OtpService(
            OtpChallengeRepository challengeRepository,
            OtpVerificationGrantRepository grantRepository,
            UserAccountRepository userAccountRepository,
            OtpProvider otpProvider,
            ObjectProvider<DevelopmentOtpProvider> developmentOtpProvider,
            RateLimitService rateLimitService,
            SecurityHashService hashService,
            @Value("${app.security.expose-development-otp:false}") boolean exposeDevelopmentCode) {
        this.challengeRepository = challengeRepository;
        this.grantRepository = grantRepository;
        this.userAccountRepository = userAccountRepository;
        this.otpProvider = otpProvider;
        this.developmentOtpProvider = developmentOtpProvider;
        this.rateLimitService = rateLimitService;
        this.hashService = hashService;
        this.exposeDevelopmentCode = exposeDevelopmentCode;
    }

    @Transactional
    public OtpChallengeResponse requestChallenge(OtpChallengeRequest request, String remoteAddress) {
        if (request.purpose() == OtpPurpose.PHONE_VERIFICATION) {
            throw new InvalidRequestException("Phone verification challenges require an authenticated profile request.");
        }
        return createChallenge(request, remoteAddress);
    }

    @Transactional
    public OtpChallengeResponse requestPhoneVerificationChallenge(String phoneNumber, String remoteAddress) {
        return createChallenge(
                new OtpChallengeRequest(phoneNumber, OtpPurpose.PHONE_VERIFICATION),
                remoteAddress);
    }

    private OtpChallengeResponse createChallenge(OtpChallengeRequest request, String remoteAddress) {
        String phoneNumber = PhoneNumbers.normalize(request.phoneNumber());
        OtpPurpose purpose = request.purpose();
        rateLimitService.assertOtpRequestAllowed(phoneNumber, remoteAddress);

        Instant now = Instant.now();
        challengeRepository.findFirstByPhoneNumberAndPurposeOrderByCreatedAtDesc(phoneNumber, purpose)
                .filter(latest -> latest.getResendAfter().isAfter(now))
                .ifPresent(latest -> {
                    throw new RateLimitExceededException("Wait before requesting another verification code.");
                });

        boolean eligible = shouldSend(phoneNumber, purpose);
        String code = generateCode();
        challengeRepository.consumeOutstanding(phoneNumber, purpose, now);
        OtpChallenge challenge = challengeRepository.save(OtpChallenge.issue(
                phoneNumber,
                purpose,
                hashService.hash("otp/" + purpose.name(), challengeCodeMaterial(phoneNumber, code)),
                now,
                now.plus(OTP_LIFETIME),
                now.plus(RESEND_COOLDOWN)));

        rateLimitService.recordOtpRequest(phoneNumber, remoteAddress);
        if (eligible) {
            otpProvider.sendOtp(challenge.getId(), phoneNumber, code);
        }

        String developmentCode = null;
        if (eligible && exposeDevelopmentCode) {
            DevelopmentOtpProvider developmentProvider = developmentOtpProvider.getIfAvailable();
            if (developmentProvider != null) {
                developmentCode = developmentProvider.codeFor(challenge.getId());
            }
        }
        return new OtpChallengeResponse(
                challenge.getId(),
                challenge.getExpiresAt(),
                challenge.getResendAfter(),
                "If the number is eligible, a code has been sent.",
                developmentCode);
    }

    @Transactional(noRollbackFor = OtpRejectedException.class)
    public OtpVerificationResponse verifyChallenge(UUID challengeId, String code, String remoteAddress) {
        return verifyChallengeInternal(challengeId, code, remoteAddress, false);
    }

    @Transactional(noRollbackFor = OtpRejectedException.class)
    public OtpVerificationResponse verifyPhoneChallenge(UUID challengeId, String code, String remoteAddress) {
        return verifyChallengeInternal(challengeId, code, remoteAddress, true);
    }

    private OtpVerificationResponse verifyChallengeInternal(
            UUID challengeId,
            String code,
            String remoteAddress,
            boolean allowPhoneVerification) {
        rateLimitService.assertAndRecordOtpVerificationAddress(remoteAddress);
        OtpChallenge challenge = challengeRepository.findByIdForUpdate(challengeId)
                .orElseThrow(() -> {
                    logOtpFailure("auth.otp.verification.failure");
                    return new OtpRejectedException();
                });
        if (challenge.getPurpose() == OtpPurpose.PHONE_VERIFICATION && !allowPhoneVerification) {
            logOtpFailure("auth.otp.verification.failure");
            throw new OtpRejectedException();
        }
        rateLimitService.assertAndRecordOtpVerificationPhone(challenge.getPhoneNumber());
        Instant now = Instant.now();

        if (challenge.isConsumed() || challenge.isExpired(now) || challenge.getAttemptCount() >= MAX_ATTEMPTS) {
            logOtpFailure("auth.otp.verification.failure");
            throw new OtpRejectedException();
        }

        String presentedHash = hashService.hash(
                "otp/" + challenge.getPurpose().name(),
                challengeCodeMaterial(challenge.getPhoneNumber(), code));
        if (!hashService.matches(challenge.getOtpHash(), presentedHash)) {
            challenge.recordFailedAttempt();
            logOtpFailure("auth.otp.verification.failure");
            throw new OtpRejectedException();
        }

        challenge.consume(now);
        String rawGrant = newOpaqueGrant();
        OtpVerificationGrant grant = grantRepository.save(OtpVerificationGrant.issue(
                hashService.hash("verification-grant", rawGrant),
                challenge.getPhoneNumber(),
                challenge.getPurpose(),
                now,
                now.plus(GRANT_LIFETIME)));
        return new OtpVerificationResponse(rawGrant, grant.getExpiresAt());
    }

    @Transactional
    public String consumeGrant(String rawGrant, String phoneNumber, OtpPurpose purpose) {
        if (rawGrant == null || rawGrant.isBlank()) {
            throw new OtpRejectedException();
        }
        String normalizedPhone = PhoneNumbers.normalize(phoneNumber);
        OtpVerificationGrant grant = grantRepository.findByGrantHashForUpdate(
                        hashService.hash("verification-grant", rawGrant))
                .orElseThrow(OtpRejectedException::new);
        Instant now = Instant.now();
        if (!grant.isUsable(now, normalizedPhone, purpose)) {
            throw new OtpRejectedException();
        }
        grant.consume(now);
        return normalizedPhone;
    }

    @Transactional
    public String consumeGrant(String rawGrant, OtpPurpose purpose) {
        if (rawGrant == null || rawGrant.isBlank()) {
            throw new OtpRejectedException();
        }
        OtpVerificationGrant grant = grantRepository.findByGrantHashForUpdate(
                        hashService.hash("verification-grant", rawGrant))
                .orElseThrow(OtpRejectedException::new);
        Instant now = Instant.now();
        if (!grant.isUsable(now, grant.getPhoneNumber(), purpose)) {
            throw new OtpRejectedException();
        }
        grant.consume(now);
        return grant.getPhoneNumber();
    }

    private boolean shouldSend(String phoneNumber, OtpPurpose purpose) {
        UserAccount account = userAccountRepository.findByPhoneNumber(phoneNumber).orElse(null);
        return switch (purpose) {
            case WORKER_REGISTRATION, EMPLOYER_REGISTRATION -> account == null;
            case PASSWORD_RECOVERY -> account != null
                    && account.getStatus() == AccountStatus.ACTIVE
                    && account.isPhoneVerified();
            case PHONE_VERIFICATION -> account != null
                    && account.getStatus() == AccountStatus.ACTIVE;
        };
    }

    private String generateCode() {
        return "%06d".formatted(secureRandom.nextInt(1_000_000));
    }

    private String newOpaqueGrant() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String challengeCodeMaterial(String phoneNumber, String code) {
        return phoneNumber + ":" + code;
    }

    private void logOtpFailure(String event) {
        LOGGER.atWarn().addKeyValue("event", event).log("OTP verification rejected");
    }
}
