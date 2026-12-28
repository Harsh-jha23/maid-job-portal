package ai.saathi.portal.service;

import java.time.Duration;
import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.repository.OtpChallengeRepository;
import ai.saathi.portal.repository.OtpVerificationGrantRepository;
import ai.saathi.portal.repository.SecurityRateLimitEventRepository;

@Component
public class SecurityDataCleanup {
    private final OtpChallengeRepository challengeRepository;
    private final OtpVerificationGrantRepository grantRepository;
    private final SecurityRateLimitEventRepository rateLimitEventRepository;

    public SecurityDataCleanup(
            OtpChallengeRepository challengeRepository,
            OtpVerificationGrantRepository grantRepository,
            SecurityRateLimitEventRepository rateLimitEventRepository) {
        this.challengeRepository = challengeRepository;
        this.grantRepository = grantRepository;
        this.rateLimitEventRepository = rateLimitEventRepository;
    }

    @Scheduled(fixedDelayString = "${app.security.cleanup-interval-ms:3600000}")
    @Transactional
    public void deleteExpiredSecurityRecords() {
        Instant oneDayAgo = Instant.now().minus(Duration.ofDays(1));
        challengeRepository.deleteExpiredBefore(oneDayAgo);
        grantRepository.deleteExpiredBefore(oneDayAgo);
        rateLimitEventRepository.deleteOlderThan(oneDayAgo);
    }
}
