package ai.saathi.portal.service;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.Valid;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import ai.saathi.portal.dto.EmployerRegistrationRequest;
import ai.saathi.portal.dto.SessionResponse;
import ai.saathi.portal.dto.WorkerRegistrationRequest;
import ai.saathi.portal.entity.EmployerProfile;
import ai.saathi.portal.entity.OtpPurpose;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.entity.WorkerProfile;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.mapper.UserAccountMapper;
import ai.saathi.portal.repository.EmployerProfileRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.WorkerProfileRepository;
import ai.saathi.portal.security.PasswordPolicy;
import ai.saathi.portal.security.PhoneNumbers;

@Service
@Validated
public class RegistrationService {
    private final UserAccountRepository userAccountRepository;
    private final WorkerProfileRepository workerProfileRepository;
    private final EmployerProfileRepository employerProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final UserAccountMapper userAccountMapper;

    public RegistrationService(
            UserAccountRepository userAccountRepository,
            WorkerProfileRepository workerProfileRepository,
            EmployerProfileRepository employerProfileRepository,
            PasswordEncoder passwordEncoder,
            OtpService otpService,
            UserAccountMapper userAccountMapper) {
        this.userAccountRepository = userAccountRepository;
        this.workerProfileRepository = workerProfileRepository;
        this.employerProfileRepository = employerProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpService = otpService;
        this.userAccountMapper = userAccountMapper;
    }

    @Transactional
    public SessionResponse registerWorker(@Valid WorkerRegistrationRequest request) {
        PasswordPolicy.validateBcryptInput(request.password());
        String phoneNumber = otpService.consumeGrant(
                request.phoneVerificationGrant(),
                request.phoneNumber(),
                OtpPurpose.WORKER_REGISTRATION);
        ensurePhoneAvailable(phoneNumber);
        validateSalaryRange(request.preferredSalaryMin(), request.preferredSalaryMax());
        UserAccount account = userAccountRepository.save(UserAccount.registered(
                phoneNumber,
                passwordEncoder.encode(request.password()),
                UserRole.WORKER));
        workerProfileRepository.save(WorkerProfile.create(
                account,
                request.fullName().trim(),
                request.dateOfBirth(),
                request.city().trim(),
                request.locality().trim(),
                request.preferredSalaryMin(),
                request.preferredSalaryMax(),
                request.skillsSummary()));
        return userAccountMapper.toSessionResponse(account);
    }

    @Transactional
    public SessionResponse registerEmployer(@Valid EmployerRegistrationRequest request) {
        PasswordPolicy.validateBcryptInput(request.password());
        String phoneNumber = otpService.consumeGrant(
                request.phoneVerificationGrant(),
                request.phoneNumber(),
                OtpPurpose.EMPLOYER_REGISTRATION);
        ensurePhoneAvailable(phoneNumber);
        UserAccount account = userAccountRepository.save(UserAccount.registered(
                phoneNumber,
                passwordEncoder.encode(request.password()),
                UserRole.EMPLOYER));
        employerProfileRepository.save(EmployerProfile.create(
                account,
                request.displayName().trim(),
                request.description(),
                request.city().trim(),
                request.locality().trim()));
        return userAccountMapper.toSessionResponse(account);
    }

    private void ensurePhoneAvailable(String phoneNumber) {
        if (userAccountRepository.existsByPhoneNumber(phoneNumber)) {
            throw new ConflictException("The account could not be created for this phone number.");
        }
    }

    private void validateSalaryRange(BigDecimal minimum, BigDecimal maximum) {
        if (minimum != null && maximum != null && minimum.compareTo(maximum) > 0) {
            throw new InvalidRequestException("Minimum preferred pay cannot exceed maximum preferred pay.");
        }
    }
}
