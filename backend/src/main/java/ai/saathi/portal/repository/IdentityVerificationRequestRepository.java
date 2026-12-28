package ai.saathi.portal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ai.saathi.portal.entity.IdentityVerificationRequest;
import ai.saathi.portal.entity.VerificationStatus;

public interface IdentityVerificationRequestRepository
        extends JpaRepository<IdentityVerificationRequest, UUID> {
    List<IdentityVerificationRequest> findByStatusOrderByCreatedAtAsc(
            VerificationStatus status,
            Pageable pageable);

    List<IdentityVerificationRequest> findByStatusAndUserAccount_RoleOrderByCreatedAtAsc(
            VerificationStatus status,
            ai.saathi.portal.entity.UserRole role,
            Pageable pageable);

    List<IdentityVerificationRequest> findByUserAccount_IdOrderByCreatedAtDesc(UUID userId);

    List<IdentityVerificationRequest> findByStatusOrderByCreatedAtAsc(
            VerificationStatus status);

    long countByStatusAndUserAccount_Role(VerificationStatus status, ai.saathi.portal.entity.UserRole role);

    boolean existsByUserAccount_IdAndStatus(UUID userId, VerificationStatus status);

    Optional<IdentityVerificationRequest> findByIdAndUserAccount_Id(UUID id, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from IdentityVerificationRequest request where request.id = :id")
    Optional<IdentityVerificationRequest> findByIdForUpdate(@Param("id") UUID id);
}
