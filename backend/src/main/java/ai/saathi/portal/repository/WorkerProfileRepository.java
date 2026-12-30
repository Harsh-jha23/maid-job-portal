package ai.saathi.portal.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ai.saathi.portal.entity.WorkerProfile;

public interface WorkerProfileRepository extends JpaRepository<WorkerProfile, UUID> {
    Optional<WorkerProfile> findByUserAccount_Id(UUID userAccountId);

    boolean existsByUserAccount_Id(UUID userAccountId);

}
