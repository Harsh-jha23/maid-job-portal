package ai.saathi.portal.mapper;

import java.util.List;

import org.springframework.stereotype.Component;

import ai.saathi.portal.dto.EmployerPublicProfileResponse;
import ai.saathi.portal.dto.EmployerProfileResponse;
import ai.saathi.portal.dto.WorkerPublicProfileResponse;
import ai.saathi.portal.dto.WorkerProfileResponse;
import ai.saathi.portal.entity.WorkerProfileAttributeType;
import ai.saathi.portal.entity.EmployerProfile;
import ai.saathi.portal.entity.WorkerProfile;

@Component
public class ProfileMapper {
    public WorkerProfileResponse toResponse(WorkerProfile profile) {
        return new WorkerProfileResponse(
                profile.getId(),
                profile.getUserAccount().getId(),
                profile.getFullName(),
                profile.getUserAccount().getPhoneNumber(),
                profile.getUserAccount().isPhoneVerified(),
                profile.getDateOfBirth(),
                profile.getGender(),
                profile.getCity(),
                profile.getLocality(),
                profile.getState(),
                profile.getPostalCode(),
                profile.getPreferredSalaryMin(),
                profile.getPreferredSalaryMax(),
                profile.getExpectedSalary(),
                profile.getPaymentFrequency(),
                profile.getExperienceYears(),
                profile.getExperienceSummary(),
                profile.getSkillsSummary(),
                profile.getWorkingHours(),
                profile.getAvailability(),
                profile.getVisibility(),
                profile.getVerificationStatus(),
                profile.getPhotoObjectKey() == null ? null : "/api/v1/worker/profile/photo",
                values(profile, WorkerProfileAttributeType.WORK_CATEGORY),
                values(profile, WorkerProfileAttributeType.SKILL),
                values(profile, WorkerProfileAttributeType.LANGUAGE),
                profile.getPreferredLocations().stream()
                        .map(location -> new WorkerProfileResponse.PreferredLocation(
                                location.getCity(),
                                location.getLocality(),
                                location.getState(),
                                location.getPostalCode()))
                        .toList(),
                completionPercentage(
                        profile.getFullName(),
                        profile.getDateOfBirth(),
                        profile.getUserAccount().isPhoneVerified(),
                        profile.getCity(),
                        profile.getLocality(),
                        profile.getState(),
                        profile.getPostalCode(),
                        values(profile, WorkerProfileAttributeType.WORK_CATEGORY),
                        values(profile, WorkerProfileAttributeType.SKILL),
                        values(profile, WorkerProfileAttributeType.LANGUAGE),
                        profile.getAvailability()),
                profile.getCreatedAt(),
                profile.getUpdatedAt());
    }

    public EmployerProfileResponse toResponse(EmployerProfile profile) {
        return new EmployerProfileResponse(
                profile.getId(),
                profile.getUserAccount().getId(),
                profile.getDisplayName(),
                profile.getUserAccount().getPhoneNumber(),
                profile.getUserAccount().isPhoneVerified(),
                profile.getEmail(),
                profile.getDescription(),
                profile.getResidentialAddress(),
                profile.getCity(),
                profile.getLocality(),
                profile.getState(),
                profile.getPostalCode(),
                profile.getPropertyType(),
                profile.getVisibility(),
                profile.getVerificationStatus(),
                completionPercentage(
                        profile.getDisplayName(),
                        profile.getUserAccount().isPhoneVerified(),
                        profile.getEmail(),
                        profile.getResidentialAddress(),
                        profile.getCity(),
                        profile.getLocality(),
                        profile.getState(),
                        profile.getPostalCode(),
                        profile.getPropertyType()),
                profile.getCreatedAt(),
                profile.getUpdatedAt());
    }

    public WorkerPublicProfileResponse toPublicResponse(WorkerProfile profile) {
        return new WorkerPublicProfileResponse(
                profile.getId(),
                profile.getFullName(),
                profile.getCity(),
                profile.getLocality(),
                profile.getExperienceYears(),
                profile.getExperienceSummary(),
                values(profile, WorkerProfileAttributeType.WORK_CATEGORY),
                values(profile, WorkerProfileAttributeType.SKILL),
                values(profile, WorkerProfileAttributeType.LANGUAGE),
                profile.getPreferredLocations().stream()
                        .map(location -> new WorkerProfileResponse.PreferredLocation(
                                location.getCity(),
                                location.getLocality(),
                                location.getState(),
                                null))
                        .toList(),
                profile.getExpectedSalary(),
                profile.getPaymentFrequency(),
                profile.getAvailability(),
                profile.getVerificationStatus(),
                profile.getPhotoObjectKey() == null ? null : "/api/v1/public/profiles/workers/"
                        + profile.getId() + "/photo");
    }

    public EmployerPublicProfileResponse toPublicResponse(EmployerProfile profile) {
        return new EmployerPublicProfileResponse(
                profile.getId(),
                profile.getDisplayName(),
                profile.getDescription(),
                profile.getCity(),
                profile.getLocality(),
                profile.getPropertyType(),
                profile.getVerificationStatus());
    }

    private List<String> values(WorkerProfile profile, WorkerProfileAttributeType type) {
        return profile.getAttributes().stream()
                .filter(attribute -> attribute.getType() == type)
                .map(attribute -> attribute.getValue())
                .toList();
    }

    private int completionPercentage(Object... fields) {
        long complete = java.util.Arrays.stream(fields)
                .filter(value -> value instanceof Boolean bool ? bool : value != null)
                .count();
        return (int) Math.round(100.0 * complete / fields.length);
    }
}
