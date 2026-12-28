package ai.saathi.portal.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ai.saathi.portal.entity.AccountStatus;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {
    Optional<UserAccount> findByPhoneNumber(String phoneNumber);

    boolean existsByPhoneNumber(String phoneNumber);

    boolean existsByRole(UserRole role);

    long countByRoleAndStatus(UserRole role, AccountStatus status);
    long countByRole(UserRole role);
    long countByStatus(AccountStatus status);

    boolean existsByIdAndStatusAndPhoneVerifiedAndCredentialVersion(
            UUID id,
            AccountStatus status,
            boolean phoneVerified,
            int credentialVersion);

    @Query("""
            select account from UserAccount account
            where (:phoneNumber is null or account.phoneNumber like concat('%', :phoneNumber, '%'))
              and (:role is null or account.role = :role)
              and (:status is null or account.status = :status)
            """)
    Page<UserAccount> search(
            @Param("phoneNumber") String phoneNumber,
            @Param("role") UserRole role,
            @Param("status") AccountStatus status,
            Pageable pageable);

    @Query("""
            select distinct account from UserAccount account
            left join WorkerProfile worker on worker.userAccount.id = account.id
            left join EmployerProfile employer on employer.userAccount.id = account.id
            where (:search is null
                   or lower(account.phoneNumber) like concat('%', lower(:search), '%')
                   or lower(coalesce(worker.fullName, '')) like concat('%', lower(:search), '%')
                   or lower(coalesce(employer.displayName, '')) like concat('%', lower(:search), '%'))
              and (:role is null or account.role = :role)
              and (:status is null or account.status = :status)
              and account.role <> ai.saathi.portal.entity.UserRole.ADMIN
            """)
    Page<UserAccount> searchDirectory(
            @Param("search") String search,
            @Param("role") UserRole role,
            @Param("status") AccountStatus status,
            Pageable pageable);
}
