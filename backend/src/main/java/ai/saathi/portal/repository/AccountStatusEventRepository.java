package ai.saathi.portal.repository;

import java.util.UUID;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import ai.saathi.portal.entity.AccountStatusEvent;

public interface AccountStatusEventRepository extends JpaRepository<AccountStatusEvent, UUID> {
    List<AccountStatusEvent> findByUserAccount_IdOrderByCreatedAtDesc(UUID userId);
}
