package ai.saathi.portal.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.dto.OtpChallengeResponse;
import ai.saathi.portal.dto.OtpVerificationResponse;
import ai.saathi.portal.entity.OtpPurpose;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.security.PhoneNumbers;

@Service
public class PhoneVerificationService {
    private final UserAccountRepository userAccountRepository;
    private final OtpService otpService;

    public PhoneVerificationService(UserAccountRepository userAccountRepository, OtpService otpService) {
        this.userAccountRepository = userAccountRepository;
        this.otpService = otpService;
    }

    @Transactional
    public OtpChallengeResponse request(UUID userId, String phoneNumber, String remoteAddress) {
        UserAccount account = requireAccount(userId);
        if (!account.getPhoneNumber().equals(PhoneNumbers.normalize(phoneNumber))) {
            throw new InvalidRequestException("Verification can only be requested for the account phone number.");
        }
        return otpService.requestPhoneVerificationChallenge(phoneNumber, remoteAddress);
    }

    @Transactional
    public String verify(
            UUID userId,
            UUID challengeId,
            String code,
            String remoteAddress) {
        UserAccount account = requireAccount(userId);
        OtpVerificationResponse verification =
                otpService.verifyPhoneChallenge(challengeId, code, remoteAddress);
        String verifiedPhone = otpService.consumeGrant(
                verification.verificationGrant(),
                account.getPhoneNumber(),
                OtpPurpose.PHONE_VERIFICATION);
        if (!account.getPhoneNumber().equals(verifiedPhone)) {
            throw new InvalidRequestException("The verified phone number does not match this account.");
        }
        account.markPhoneVerified();
        return account.getPhoneNumber();
    }

    private UserAccount requireAccount(UUID userId) {
        return userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
    }
}
