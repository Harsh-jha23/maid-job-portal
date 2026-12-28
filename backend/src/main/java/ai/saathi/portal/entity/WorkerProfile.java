package ai.saathi.portal.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "worker_profiles",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_worker_profiles_user_id",
                columnNames = "user_id"),
        indexes = @Index(
                name = "idx_worker_profiles_city_locality",
                columnList = "city,locality"))
public class WorkerProfile extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_worker_profiles_user"))
    private UserAccount userAccount;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "city", nullable = false, length = 80)
    private String city;

    @Column(name = "locality", nullable = false, length = 100)
    private String locality;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", length = 32)
    private Gender gender;

    @Column(name = "state", length = 100)
    private String state;

    @Column(name = "postal_code", length = 12)
    private String postalCode;

    @Column(name = "experience_summary", length = 2000)
    private String experienceSummary;

    @Column(name = "experience_years", precision = 4, scale = 1)
    private BigDecimal experienceYears;

    @Column(name = "expected_salary", precision = 12, scale = 2)
    private BigDecimal expectedSalary;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_frequency", length = 16)
    private PaymentFrequency paymentFrequency;

    @Column(name = "working_hours", length = 100)
    private String workingHours;

    @Enumerated(EnumType.STRING)
    @Column(name = "availability", length = 32)
    private Availability availability;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 32)
    private ProfileVisibility visibility = ProfileVisibility.PRIVATE;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 24)
    private VerificationStatus verificationStatus = VerificationStatus.NOT_SUBMITTED;

    @Column(name = "photo_object_key", length = 200)
    private String photoObjectKey;

    @Column(name = "photo_content_type", length = 32)
    private String photoContentType;

    @Column(name = "preferred_salary_min", precision = 12, scale = 2)
    private BigDecimal preferredSalaryMin;

    @Column(name = "preferred_salary_max", precision = 12, scale = 2)
    private BigDecimal preferredSalaryMax;

    @Column(name = "skills_summary", length = 1000)
    private String skillsSummary;

    @OneToMany(mappedBy = "profile", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    private List<WorkerProfileAttribute> attributes = new ArrayList<>();

    @OneToMany(mappedBy = "profile", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    private List<WorkerPreferredLocation> preferredLocations = new ArrayList<>();

    protected WorkerProfile() {
    }

    public static WorkerProfile create(
            UserAccount userAccount,
            String fullName,
            LocalDate dateOfBirth,
            String city,
            String locality,
            BigDecimal preferredSalaryMin,
            BigDecimal preferredSalaryMax,
            String skillsSummary) {
        WorkerProfile profile = new WorkerProfile();
        profile.userAccount = userAccount;
        profile.fullName = fullName;
        profile.dateOfBirth = dateOfBirth;
        profile.city = city;
        profile.locality = locality;
        profile.preferredSalaryMin = preferredSalaryMin;
        profile.preferredSalaryMax = preferredSalaryMax;
        profile.skillsSummary = skillsSummary;
        return profile;
    }

    public UUID getId() {
        return id;
    }

    public UserAccount getUserAccount() {
        return userAccount;
    }

    public String getFullName() {
        return fullName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getCity() {
        return city;
    }

    public String getLocality() {
        return locality;
    }

    public BigDecimal getPreferredSalaryMin() {
        return preferredSalaryMin;
    }

    public BigDecimal getPreferredSalaryMax() {
        return preferredSalaryMax;
    }

    public String getSkillsSummary() {
        return skillsSummary;
    }

    public Gender getGender() {
        return gender;
    }

    public String getState() {
        return state;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getExperienceSummary() {
        return experienceSummary;
    }

    public BigDecimal getExperienceYears() {
        return experienceYears;
    }

    public BigDecimal getExpectedSalary() {
        return expectedSalary;
    }

    public PaymentFrequency getPaymentFrequency() {
        return paymentFrequency;
    }

    public String getWorkingHours() {
        return workingHours;
    }

    public Availability getAvailability() {
        return availability;
    }

    public ProfileVisibility getVisibility() {
        return visibility;
    }

    public VerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public String getPhotoObjectKey() {
        return photoObjectKey;
    }

    public String getPhotoContentType() {
        return photoContentType;
    }

    public void update(
            String fullName,
            LocalDate dateOfBirth,
            Gender gender,
            String city,
            String locality,
            String state,
            String postalCode,
            BigDecimal preferredSalaryMin,
            BigDecimal preferredSalaryMax,
            BigDecimal expectedSalary,
            PaymentFrequency paymentFrequency,
            BigDecimal experienceYears,
            String experienceSummary,
            String skillsSummary,
            String workingHours,
            Availability availability,
            ProfileVisibility visibility) {
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.city = city;
        this.locality = locality;
        this.state = state;
        this.postalCode = postalCode;
        this.preferredSalaryMin = preferredSalaryMin;
        this.preferredSalaryMax = preferredSalaryMax;
        this.expectedSalary = expectedSalary;
        this.paymentFrequency = paymentFrequency;
        this.experienceYears = experienceYears;
        this.experienceSummary = experienceSummary;
        this.skillsSummary = skillsSummary;
        this.workingHours = workingHours;
        this.availability = availability;
        this.visibility = visibility;
    }

    public void setVerificationStatus(VerificationStatus verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public String replacePhoto(String objectKey, String contentType) {
        String oldObjectKey = this.photoObjectKey;
        this.photoObjectKey = objectKey;
        this.photoContentType = objectKey == null ? null : contentType;
        return oldObjectKey;
    }

    public List<WorkerProfileAttribute> getAttributes() {
        return List.copyOf(attributes);
    }

    public List<WorkerPreferredLocation> getPreferredLocations() {
        return List.copyOf(preferredLocations);
    }

    public void replaceAttributes(
            List<String> categories,
            List<String> skills,
            List<String> languages) {
        attributes.clear();
        addAttributes(WorkerProfileAttributeType.WORK_CATEGORY, categories);
        addAttributes(WorkerProfileAttributeType.SKILL, skills);
        addAttributes(WorkerProfileAttributeType.LANGUAGE, languages);
    }

    public void replacePreferredLocations(List<WorkerPreferredLocation> locations) {
        preferredLocations.clear();
        if (locations != null) {
            for (WorkerPreferredLocation location : locations) {
                preferredLocations.add(location);
            }
        }
    }

    private void addAttributes(WorkerProfileAttributeType type, List<String> values) {
        if (values == null) {
            return;
        }
        values.stream()
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .distinct()
                .forEach(value -> attributes.add(WorkerProfileAttribute.create(this, type, value)));
    }
}
