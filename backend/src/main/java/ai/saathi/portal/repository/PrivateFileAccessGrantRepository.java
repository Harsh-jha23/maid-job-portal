package ai.saathi.portal.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ai.saathi.portal.entity.PrivateFileAccessGrant;

public interface PrivateFileAccessGrantRepository extends JpaRepository<PrivateFileAccessGrant, UUID> {
    void deleteByObjectKey(String objectKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select grant from PrivateFileAccessGrant grant where grant.tokenHash = :tokenHash")
    Optional<PrivateFileAccessGrant> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);
}
