package ai.saathi.portal.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ai.saathi.portal.entity.EmployerProfile;

public interface EmployerProfileRepository extends JpaRepository<EmployerProfile, UUID> {
    Optional<EmployerProfile> findByUserAccount_Id(UUID userAccountId);

    boolean existsByUserAccount_Id(UUID userAccountId);
}
