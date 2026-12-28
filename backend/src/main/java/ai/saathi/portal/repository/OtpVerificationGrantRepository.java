package ai.saathi.portal.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ai.saathi.portal.entity.OtpVerificationGrant;

public interface OtpVerificationGrantRepository extends JpaRepository<OtpVerificationGrant, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select grant from OtpVerificationGrant grant where grant.grantHash = :grantHash")
    Optional<OtpVerificationGrant> findByGrantHashForUpdate(@Param("grantHash") String grantHash);

    @Modifying
    @Query("delete from OtpVerificationGrant grant where grant.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
