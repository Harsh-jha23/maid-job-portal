package ai.saathi.portal.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "worker_preferred_locations")
public class WorkerPreferredLocation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "profile_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_worker_preferred_locations_profile"))
    private WorkerProfile profile;

    @Column(name = "city", nullable = false, length = 80)
    private String city;

    @Column(name = "locality", length = 100)
    private String locality;

    @Column(name = "state", length = 100)
    private String state;

    @Column(name = "postal_code", length = 12)
    private String postalCode;

    protected WorkerPreferredLocation() {
    }

    public static WorkerPreferredLocation create(
            WorkerProfile profile,
            String city,
            String locality,
            String state,
            String postalCode) {
        WorkerPreferredLocation location = new WorkerPreferredLocation();
        location.profile = profile;
        location.city = city;
        location.locality = locality;
        location.state = state;
        location.postalCode = postalCode;
        return location;
    }

    public String getCity() {
        return city;
    }

    public String getLocality() {
        return locality;
    }

    public String getState() {
        return state;
    }

    public String getPostalCode() {
        return postalCode;
    }
}
