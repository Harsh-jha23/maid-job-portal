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

import ai.saathi.portal.entity.OtpChallenge;
import ai.saathi.portal.entity.OtpPurpose;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, UUID> {
    Optional<OtpChallenge> findFirstByPhoneNumberAndPurposeOrderByCreatedAtDesc(
            String phoneNumber,
            OtpPurpose purpose);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select challenge from OtpChallenge challenge where challenge.id = :id")
    Optional<OtpChallenge> findByIdForUpdate(@Param("id") UUID id);

    @Modifying
    @Query("""
            update OtpChallenge challenge
            set challenge.consumedAt = :now
            where challenge.phoneNumber = :phoneNumber
              and challenge.purpose = :purpose
              and challenge.consumedAt is null
            """)
    int consumeOutstanding(
            @Param("phoneNumber") String phoneNumber,
            @Param("purpose") OtpPurpose purpose,
            @Param("now") Instant now);

    @Modifying
    @Query("delete from OtpChallenge challenge where challenge.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
