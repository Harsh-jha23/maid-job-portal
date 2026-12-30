package ai.saathi.portal.repository;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ai.saathi.portal.entity.RateLimitCategory;
import ai.saathi.portal.entity.SecurityRateLimitEvent;

public interface SecurityRateLimitEventRepository extends JpaRepository<SecurityRateLimitEvent, UUID> {
    long countByCategoryAndKeyHashAndCreatedAtAfter(
            RateLimitCategory category,
            String keyHash,
            Instant after);

    @Modifying
    @Query("delete from SecurityRateLimitEvent event where event.createdAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
