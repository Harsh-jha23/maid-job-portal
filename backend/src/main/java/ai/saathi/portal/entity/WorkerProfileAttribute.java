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
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "worker_profile_attributes")
public class WorkerProfileAttribute {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "profile_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_worker_profile_attributes_profile"))
    private WorkerProfile profile;

    @Enumerated(EnumType.STRING)
    @Column(name = "attribute_type", nullable = false, length = 24)
    private WorkerProfileAttributeType type;

    @Column(name = "value", nullable = false, length = 100)
    private String value;

    protected WorkerProfileAttribute() {
    }

    public static WorkerProfileAttribute create(
            WorkerProfile profile,
            WorkerProfileAttributeType type,
            String value) {
        WorkerProfileAttribute attribute = new WorkerProfileAttribute();
        attribute.profile = profile;
        attribute.type = type;
        attribute.value = value;
        return attribute;
    }

    public WorkerProfileAttributeType getType() {
        return type;
    }

    public String getValue() {
        return value;
    }
}
