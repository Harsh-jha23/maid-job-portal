package ai.saathi.portal.service;

import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.entity.RateLimitCategory;
import ai.saathi.portal.entity.SecurityRateLimitEvent;
import ai.saathi.portal.exception.RateLimitExceededException;
import ai.saathi.portal.repository.SecurityRateLimitEventRepository;
import ai.saathi.portal.security.SecurityHashService;

@Service
public class RateLimitService {
    private static final Logger LOGGER = LoggerFactory.getLogger(RateLimitService.class);

    private final SecurityRateLimitEventRepository eventRepository;
    private final SecurityHashService hashService;

    public RateLimitService(
            SecurityRateLimitEventRepository eventRepository,
            SecurityHashService hashService) {
        this.eventRepository = eventRepository;
        this.hashService = hashService;
    }

    @Transactional(readOnly = true)
    public void assertOtpRequestAllowed(String phoneNumber, String remoteAddress) {
        Instant hourAgo = Instant.now().minus(Duration.ofHours(1));
        if (count(RateLimitCategory.OTP_PHONE, phoneNumber, hourAgo) >= 5
                || count(RateLimitCategory.OTP_IP, remoteAddress, hourAgo) >= 20) {
            logAbuse("auth.otp.request.rate_limited");
            throw new RateLimitExceededException("Too many code requests. Try again later.");
        }
    }

    @Transactional
    public void recordOtpRequest(String phoneNumber, String remoteAddress) {
        record(RateLimitCategory.OTP_PHONE, phoneNumber);
        record(RateLimitCategory.OTP_IP, remoteAddress);
    }

    @Transactional
    public void assertAndRecordOtpVerificationAddress(String remoteAddress) {
        Instant hourAgo = Instant.now().minus(Duration.ofHours(1));
        if (count(RateLimitCategory.OTP_VERIFY_IP, remoteAddress, hourAgo) >= 50) {
            logAbuse("auth.otp.verification.rate_limited");
            throw new RateLimitExceededException("Too many verification attempts. Try again later.");
        }
        record(RateLimitCategory.OTP_VERIFY_IP, remoteAddress);
    }

    @Transactional
    public void assertAndRecordOtpVerificationPhone(String phoneNumber) {
        Instant hourAgo = Instant.now().minus(Duration.ofHours(1));
        if (count(RateLimitCategory.OTP_VERIFY_PHONE, phoneNumber, hourAgo) >= 20) {
            logAbuse("auth.otp.verification.rate_limited");
            throw new RateLimitExceededException("Too many verification attempts. Try again later.");
        }
        record(RateLimitCategory.OTP_VERIFY_PHONE, phoneNumber);
    }

    @Transactional(readOnly = true)
    public void assertLoginAllowed(String phoneNumber, String remoteAddress) {
        Instant fifteenMinutesAgo = Instant.now().minus(Duration.ofMinutes(15));
        if (count(RateLimitCategory.LOGIN_PHONE, phoneNumber, fifteenMinutesAgo) >= 5
                || count(RateLimitCategory.LOGIN_IP, remoteAddress, fifteenMinutesAgo) >= 20) {
            logAbuse("auth.login.rate_limited");
            throw new RateLimitExceededException("Too many sign-in attempts. Try again later.");
        }
    }

    @Transactional
    public void recordLoginFailure(String phoneNumber, String remoteAddress) {
        record(RateLimitCategory.LOGIN_PHONE, phoneNumber);
        record(RateLimitCategory.LOGIN_IP, remoteAddress);
    }

    private long count(RateLimitCategory category, String value, Instant after) {
        return eventRepository.countByCategoryAndKeyHashAndCreatedAtAfter(
                category,
                hashService.hash("rate-limit/" + category.name(), value),
                after);
    }

    private void record(RateLimitCategory category, String value) {
        eventRepository.save(SecurityRateLimitEvent.create(
                category,
                hashService.hash("rate-limit/" + category.name(), value),
                Instant.now()));
    }

    private void logAbuse(String event) {
        LOGGER.atWarn().addKeyValue("event", event).log("Request rate limit exceeded");
    }
}
