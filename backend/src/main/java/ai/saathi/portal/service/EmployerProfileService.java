package ai.saathi.portal.service;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import ai.saathi.portal.dto.EmployerProfileRequest;
import ai.saathi.portal.dto.EmployerProfileResponse;
import ai.saathi.portal.entity.EmployerProfile;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.entity.ProfileVisibility;
import ai.saathi.portal.exception.ConflictException;
import ai.saathi.portal.exception.InvalidRequestException;
import ai.saathi.portal.exception.ResourceNotFoundException;
import ai.saathi.portal.mapper.ProfileMapper;
import ai.saathi.portal.repository.EmployerProfileRepository;
import ai.saathi.portal.repository.UserAccountRepository;

@Service
@Validated
public class EmployerProfileService {
    private final UserAccountRepository userAccountRepository;
    private final EmployerProfileRepository employerProfileRepository;
    private final ProfileMapper profileMapper;

    public EmployerProfileService(
            UserAccountRepository userAccountRepository,
            EmployerProfileRepository employerProfileRepository,
            ProfileMapper profileMapper) {
        this.userAccountRepository = userAccountRepository;
        this.employerProfileRepository = employerProfileRepository;
        this.profileMapper = profileMapper;
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #userId")
    public EmployerProfileResponse createProfile(UUID userId, @Valid EmployerProfileRequest request) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The account was not found."));
        if (account.getRole() != UserRole.EMPLOYER) {
            throw new InvalidRequestException("An employer profile requires an employer account.");
        }
        if (employerProfileRepository.existsByUserAccount_Id(userId)) {
            throw new ConflictException("An employer profile already exists for this account.");
        }
        EmployerProfile profile = EmployerProfile.create(
                account,
                request.displayName().trim(),
                request.email(),
                request.description(),
                request.city().trim(),
                request.locality().trim());
        updateFields(profile, request);
        return profileMapper.toResponse(employerProfileRepository.save(profile));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #userId")
    public EmployerProfileResponse getRequired(UUID userId) {
        return employerProfileRepository.findByUserAccount_Id(userId)
                .map(profileMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("The employer profile was not found."));
    }

    @Transactional
    @PreAuthorize("hasRole('EMPLOYER') and principal.userId == #userId")
    public EmployerProfileResponse updateProfile(UUID userId, @Valid EmployerProfileRequest request) {
        EmployerProfile profile = employerProfileRepository.findByUserAccount_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("The employer profile was not found."));
        updateFields(profile, request);
        return profileMapper.toResponse(profile);
    }

    @Transactional(readOnly = true)
    public EmployerProfileResponse getForAdmin(UUID userId) {
        return employerProfileRepository.findByUserAccount_Id(userId)
                .map(profileMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("The employer profile was not found."));
    }

    @Transactional(readOnly = true)
    public ai.saathi.portal.dto.EmployerPublicProfileResponse getPublic(UUID profileId) {
        EmployerProfile profile = employerProfileRepository.findById(profileId)
                .filter(item -> item.getVisibility() == ProfileVisibility.PUBLIC
                        && item.getUserAccount().getStatus() == ai.saathi.portal.entity.AccountStatus.ACTIVE
                        && item.getUserAccount().isPhoneVerified())
                .orElseThrow(() -> new ResourceNotFoundException("The employer profile was not found."));
        return profileMapper.toPublicResponse(profile);
    }

    private void updateFields(EmployerProfile profile, EmployerProfileRequest request) {
        ProfileVisibility visibility = request.visibility() == null
                ? ProfileVisibility.PRIVATE
                : request.visibility();
        if (visibility != ProfileVisibility.PRIVATE && visibility != ProfileVisibility.PUBLIC) {
            throw new InvalidRequestException("Employers may choose private or worker-visible profile access.");
        }
        profile.update(
                request.displayName().trim(),
                request.email() == null ? null : request.email().trim(),
                request.description(),
                request.residentialAddress(),
                request.city().trim(),
                request.locality().trim(),
                request.state().trim(),
                request.postalCode().trim(),
                request.propertyType(),
                visibility);
    }
}
