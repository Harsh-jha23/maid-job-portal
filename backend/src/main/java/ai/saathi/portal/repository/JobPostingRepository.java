package ai.saathi.portal.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ai.saathi.portal.entity.JobPosting;
import ai.saathi.portal.entity.JobStatus;

public interface JobPostingRepository extends JpaRepository<JobPosting, UUID> {
    long countByStatus(JobStatus status);

    @Query("""
            select count(job) from JobPosting job
            join job.employer employer
            where job.status = ai.saathi.portal.entity.JobStatus.ACTIVE
              and job.expiresAt > :now
              and employer.status = ai.saathi.portal.entity.AccountStatus.ACTIVE
            """)
    long countOpenJobs(@Param("now") Instant now);

    @Query("""
            select job from JobPosting job
            join fetch job.employer
            order by job.createdAt desc
            """)
    List<JobPosting> findAllForAdmin();

    List<JobPosting> findByStatusOrderByCreatedAtDesc(JobStatus status);

    Optional<JobPosting> findByIdAndEmployer_Id(UUID id, UUID employerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select job from JobPosting job where job.id = :jobId")
    Optional<JobPosting> findByIdForUpdate(@Param("jobId") UUID jobId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select job from JobPosting job
            where job.id = :jobId and job.employer.id = :employerId
            """)
    Optional<JobPosting> findByIdAndEmployer_IdForUpdate(
            @Param("jobId") UUID jobId, @Param("employerId") UUID employerId);

    List<JobPosting> findByEmployer_IdOrderByCreatedAtDesc(UUID employerId);

    boolean existsByEmployer_IdAndTitleIgnoreCaseAndCityIgnoreCaseAndLocalityIgnoreCaseAndStatusIn(
            UUID employerId, String title, String city, String locality, List<JobStatus> statuses);

    boolean existsByEmployer_IdAndTitleIgnoreCaseAndCityIgnoreCaseAndLocalityIgnoreCaseAndStatusInAndIdNot(
            UUID employerId, String title, String city, String locality, List<JobStatus> statuses, UUID excludedId);

    @Query("""
            select job from JobPosting job
            join job.employer employer
            where job.status = ai.saathi.portal.entity.JobStatus.ACTIVE
              and job.expiresAt > :now
              and employer.status = ai.saathi.portal.entity.AccountStatus.ACTIVE
              and (:city is null or job.city = :city)
              and (:locality is null or job.locality = :locality)
              and (:postalCode is null or job.postalCode = :postalCode)
              and job.category in :categories
              and (:salaryMin is null or job.salaryMax >= :salaryMin)
              and (:salaryMax is null or job.salaryMin <= :salaryMax)
              and (:paymentFrequency is null or job.paymentFrequency = :paymentFrequency)
              and (:minWorkingMinutes is null or job.workingHoursMinutes >= :minWorkingMinutes)
              and (:maxWorkingMinutes is null or job.workingHoursMinutes <= :maxWorkingMinutes)
              and (:accommodation is null or job.accommodationProvided = :accommodation)
              and (:food is null or job.foodProvided = :food)
              and (:search is null or lower(job.title) like concat('%', lower(:search), '%')
                   or lower(job.description) like concat('%', lower(:search), '%')
                   or lower(job.dailyDuties) like concat('%', lower(:search), '%')
                   or lower(job.category) like concat('%', lower(:search), '%'))
            order by
              case when :relevance = true and :city is not null and job.city = :city then 0
                   when :relevance = true and :locality is not null and job.locality = :locality then 1
                   when :relevance = true and :postalCode is not null and job.postalCode = :postalCode then 2
                   else 3 end,
              job.createdAt desc
            """)
    Page<JobPosting> searchOpenJobs(
            @Param("now") Instant now,
            @Param("city") String city,
            @Param("locality") String locality,
            @Param("postalCode") String postalCode,
            @Param("categories") List<String> categories,
            @Param("salaryMin") BigDecimal salaryMin,
            @Param("salaryMax") BigDecimal salaryMax,
            @Param("paymentFrequency") ai.saathi.portal.entity.PaymentFrequency paymentFrequency,
            @Param("minWorkingMinutes") Integer minWorkingMinutes,
            @Param("maxWorkingMinutes") Integer maxWorkingMinutes,
            @Param("accommodation") Boolean accommodation,
            @Param("food") Boolean food,
            @Param("search") String search,
            @Param("relevance") boolean relevance,
            Pageable pageable);

    @Query("""
            select job from JobPosting job
            where job.employer.id = :employerId
              and (:status is null or job.status = :status)
            order by job.createdAt desc
            """)
    List<JobPosting> findEmployerJobs(@Param("employerId") UUID employerId, @Param("status") JobStatus status);
}
