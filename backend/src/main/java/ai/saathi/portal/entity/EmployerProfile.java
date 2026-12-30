package ai.saathi.portal.entity;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "employer_profiles",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_employer_profiles_user_id",
                columnNames = "user_id"),
        indexes = @Index(name = "idx_employer_profiles_city", columnList = "city"))
public class EmployerProfile extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_employer_profiles_user"))
    private UserAccount userAccount;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "email", length = 254)
    private String email;

    @Column(name = "residential_address", length = 300)
    private String residentialAddress;

    @Column(name = "city", nullable = false, length = 80)
    private String city;

    @Column(name = "locality", nullable = false, length = 100)
    private String locality;

    @Column(name = "state", length = 100)
    private String state;

    @Column(name = "postal_code", length = 12)
    private String postalCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "property_type", length = 32)
    private PropertyType propertyType;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 32)
    private ProfileVisibility visibility = ProfileVisibility.PRIVATE;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 24)
    private VerificationStatus verificationStatus = VerificationStatus.NOT_SUBMITTED;

    protected EmployerProfile() {
    }

    public static EmployerProfile create(
            UserAccount userAccount,
            String displayName,
            String description,
            String city,
            String locality) {
        EmployerProfile profile = new EmployerProfile();
        profile.userAccount = userAccount;
        profile.displayName = displayName;
        profile.description = description;
        profile.city = city;
        profile.locality = locality;
        return profile;
    }

    public static EmployerProfile create(
            UserAccount userAccount,
            String displayName,
            String email,
            String description,
            String city,
            String locality) {
        EmployerProfile profile = create(userAccount, displayName, description, city, locality);
        profile.email = email;
        return profile;
    }

    public UUID getId() {
        return id;
    }

    public UserAccount getUserAccount() {
        return userAccount;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public String getCity() {
        return city;
    }

    public String getLocality() {
        return locality;
    }

    public String getEmail() {
        return email;
    }

    public String getResidentialAddress() {
        return residentialAddress;
    }

    public String getState() {
        return state;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public PropertyType getPropertyType() {
        return propertyType;
    }

    public ProfileVisibility getVisibility() {
        return visibility;
    }

    public VerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public void update(
            String displayName,
            String email,
            String description,
            String residentialAddress,
            String city,
            String locality,
            String state,
            String postalCode,
            PropertyType propertyType,
            ProfileVisibility visibility) {
        this.displayName = displayName;
        this.email = email;
        this.description = description;
        this.residentialAddress = residentialAddress;
        this.city = city;
        this.locality = locality;
        this.state = state;
        this.postalCode = postalCode;
        this.propertyType = propertyType;
        this.visibility = visibility;
    }

    public void setVerificationStatus(VerificationStatus verificationStatus) {
        this.verificationStatus = verificationStatus;
    }
}
