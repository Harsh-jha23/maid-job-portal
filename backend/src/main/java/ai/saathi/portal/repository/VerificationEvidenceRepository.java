package ai.saathi.portal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ai.saathi.portal.entity.VerificationEvidence;

public interface VerificationEvidenceRepository extends JpaRepository<VerificationEvidence, UUID> {
    Optional<VerificationEvidence> findByObjectKeyAndDeletedAtIsNull(String objectKey);

    List<VerificationEvidence> findByVerificationRequest_IdAndDeletedAtIsNull(UUID requestId);

    Optional<VerificationEvidence> findByIdAndVerificationRequest_UserAccount_IdAndDeletedAtIsNull(
            UUID id,
            UUID userId);

    Optional<VerificationEvidence> findByIdAndDeletedAtIsNull(UUID id);
}
