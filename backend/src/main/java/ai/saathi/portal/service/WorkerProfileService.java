package ai.saathi.portal.service;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import ai.saathi.portal.dto.WorkerProfileRequest;
import ai.saathi.portal.dto.WorkerProfileResponse;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.entity.WorkerProfile;
import ai.saathi.portal.entity.WorkerPreferredLocation;
import ai.saathi.portal.entity.ProfileVisibility;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.mapper.ProfileMapper;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.WorkerProfileRepository;

@Service
@Validated
public class WorkerProfileService {
    private final UserAccountRepository userAccountRepository;
    private final WorkerProfileRepository workerProfileRepository;
    private final ProfileMapper profileMapper;

    public WorkerProfileService(
            UserAccountRepository userAccountRepository,
            WorkerProfileRepository workerProfileRepository,
            ProfileMapper profileMapper) {
        this.userAccountRepository = userAccountRepository;
        this.workerProfileRepository = workerProfileRepository;
        this.profileMapper = profileMapper;
    }

    @Transactional
    @PreAuthorize("hasRole('WORKER') and principal.userId == #userId")
    public WorkerProfileResponse createProfile(UUID userId, @Valid WorkerProfileRequest request) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
        if (account.getRole() != UserRole.WORKER) {
            throw new InvalidRequestException("A worker profile requires a worker account.");
        }
        if (workerProfileRepository.existsByUserAccount_Id(userId)) {
            throw new ConflictException("A worker profile already exists for this account.");
        }
        validateSalaryRange(request.preferredSalaryMin(), request.preferredSalaryMax());
        WorkerProfile profile = WorkerProfile.create(
                account,
                request.fullName().trim(),
                request.dateOfBirth(),
                request.city().trim(),
                request.locality().trim(),
                request.preferredSalaryMin(),
                request.preferredSalaryMax(),
                request.skillsSummary());
        updateFields(profile, request);
        return profileMapper.toResponse(workerProfileRepository.save(profile));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('WORKER') and principal.userId == #userId")
    public WorkerProfileResponse getRequired(UUID userId) {
        return workerProfileRepository.findByUserAccount_Id(userId)
                .map(profileMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
    }

    @Transactional
    @PreAuthorize("hasRole('WORKER') and principal.userId == #userId")
    public WorkerProfileResponse updateProfile(UUID userId, @Valid WorkerProfileRequest request) {
        validateSalaryRange(request.preferredSalaryMin(), request.preferredSalaryMax());
        WorkerProfile profile = workerProfileRepository.findByUserAccount_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
        updateFields(profile, request);
        return profileMapper.toResponse(profile);
    }

    @Transactional(readOnly = true)
    public WorkerProfileResponse getForAdmin(UUID userId) {
        return workerProfileRepository.findByUserAccount_Id(userId)
                .map(profileMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
    }

    @Transactional(readOnly = true)
    public ai.saathi.portal.dto.WorkerPublicProfileResponse getPublic(UUID profileId) {
        WorkerProfile profile = workerProfileRepository.findById(profileId)
                .filter(item -> item.getVisibility() == ProfileVisibility.VISIBLE_TO_EMPLOYERS
                        && item.getUserAccount().getStatus() == ai.saathi.portal.entity.AccountStatus.ACTIVE
                        && item.getUserAccount().isPhoneVerified())
                .orElseThrow(() -> new ResourceNotFoundException("The worker profile was not found."));
        return profileMapper.toPublicResponse(profile);
    }

    private void updateFields(WorkerProfile profile, WorkerProfileRequest request) {
        validateSalaryRange(request.preferredSalaryMin(), request.preferredSalaryMax());
        if (request.preferredSalaryMin() != null
                && request.preferredSalaryMax() != null
                && request.preferredSalaryMin().compareTo(request.preferredSalaryMax()) > 0) {
            throw new InvalidRequestException("Minimum preferred pay cannot exceed maximum preferred pay.");
        }
        ProfileVisibility visibility = request.visibility() == null
                ? ProfileVisibility.PRIVATE
                : request.visibility();
        if (visibility != ProfileVisibility.PRIVATE
                && visibility != ProfileVisibility.VISIBLE_TO_EMPLOYERS) {
            throw new InvalidRequestException("Workers may choose private or employer-visible profile access.");
        }
        profile.update(
                request.fullName().trim(),
                request.dateOfBirth(),
                request.gender(),
                request.city().trim(),
                request.locality().trim(),
                request.state().trim(),
                request.postalCode().trim(),
                request.preferredSalaryMin(),
                request.preferredSalaryMax(),
                request.expectedSalary(),
                request.paymentFrequency(),
                request.experienceYears(),
                request.experienceSummary(),
                request.skillsSummary(),
                request.workingHours(),
                request.availability(),
                visibility);
        profile.replaceAttributes(request.workCategories(), request.skills(), request.languages());
        profile.replacePreferredLocations(request.preferredLocations() == null
                ? java.util.List.of()
                : request.preferredLocations().stream()
                        .map(location -> WorkerPreferredLocation.create(
                                profile,
                                location.city().trim(),
                                location.locality() == null ? null : location.locality().trim(),
                                location.state() == null ? null : location.state().trim(),
                                location.postalCode() == null ? null : location.postalCode().trim()))
                        .toList());
    }

    private void validateSalaryRange(BigDecimal minimum, BigDecimal maximum) {
        if (minimum != null && maximum != null && minimum.compareTo(maximum) > 0) {
            throw new InvalidRequestException("Minimum preferred pay cannot exceed maximum preferred pay.");
        }
    }
}
