package ai.saathi.portal.config;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ai.saathi.portal.entity.EmployerProfile;
import ai.saathi.portal.entity.IdentityVerificationRequest;
import ai.saathi.portal.entity.JobApplication;
import ai.saathi.portal.entity.JobData;
import ai.saathi.portal.entity.JobPosting;
import ai.saathi.portal.entity.JobStatus;
import ai.saathi.portal.entity.PaymentFrequency;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.entity.VerificationStatus;
import ai.saathi.portal.entity.WorkerProfile;
import ai.saathi.portal.repository.EmployerProfileRepository;
import ai.saathi.portal.repository.IdentityVerificationRequestRepository;
import ai.saathi.portal.repository.JobApplicationRepository;
import ai.saathi.portal.repository.JobPostingRepository;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.repository.WorkerProfileRepository;

@Component
@Profile("demo")
@ConditionalOnProperty(name = "app.demo.seed-enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataInitializer implements ApplicationRunner {
    public static final String WORKER_PHONE = "+15550100101";
    public static final String WORKER_PASSWORD = "WorkerDemo#2027";
    public static final String EMPLOYER_PHONE = "+15550100102";
    public static final String EMPLOYER_PASSWORD = "EmployerDemo#2027";
    public static final String ADMIN_PHONE = "+15550100103";
    public static final String ADMIN_PASSWORD = "AdminDemo#2027";

    private static final String DEMO_JOB_TITLE = "Demo household cook and helper";
    private static final String SYNTHETIC_REVIEW_PURPOSE =
            "DEMO ONLY: Synthetic sample verification request. No identity documents were collected. "
                    + "Approving this request demonstrates the workflow and is not a real identity verification.";

    private final UserAccountRepository userAccounts;
    private final WorkerProfileRepository workerProfiles;
    private final EmployerProfileRepository employerProfiles;
    private final JobPostingRepository jobs;
    private final JobApplicationRepository applications;
    private final IdentityVerificationRequestRepository verificationRequests;
    private final PasswordEncoder passwordEncoder;

    public DemoDataInitializer(
            UserAccountRepository userAccounts,
            WorkerProfileRepository workerProfiles,
            EmployerProfileRepository employerProfiles,
            JobPostingRepository jobs,
            JobApplicationRepository applications,
            IdentityVerificationRequestRepository verificationRequests,
            PasswordEncoder passwordEncoder) {
        this.userAccounts = userAccounts;
        this.workerProfiles = workerProfiles;
        this.employerProfiles = employerProfiles;
        this.jobs = jobs;
        this.applications = applications;
        this.verificationRequests = verificationRequests;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        UserAccount worker = account(WORKER_PHONE, WORKER_PASSWORD, UserRole.WORKER);
        UserAccount employer = account(EMPLOYER_PHONE, EMPLOYER_PASSWORD, UserRole.EMPLOYER);
        account(ADMIN_PHONE, ADMIN_PASSWORD, UserRole.ADMIN);

        if (!workerProfiles.existsByUserAccount_Id(worker.getId())) {
            workerProfiles.save(WorkerProfile.create(
                    worker,
                    "Demo Worker",
                    LocalDate.of(1988, 4, 12),
                    "Bengaluru",
                    "Indiranagar",
                    new BigDecimal("16000.00"),
                    new BigDecimal("22000.00"),
                    "Synthetic profile for a household-work product demonstration."));
        }
        WorkerProfile workerProfile = workerProfiles.findByUserAccount_Id(worker.getId()).orElseThrow();

        if (!employerProfiles.existsByUserAccount_Id(employer.getId())) {
            employerProfiles.save(EmployerProfile.create(
                    employer,
                    "Demo Household",
                    "Synthetic employer profile for demonstrating job posting and applicant review.",
                    "Bengaluru",
                    "Indiranagar"));
        }

        JobPosting demoJob = jobs.findByEmployer_IdOrderByCreatedAtDesc(employer.getId()).stream()
                .filter(job -> DEMO_JOB_TITLE.equals(job.getTitle()))
                .findFirst()
                .orElseGet(() -> jobs.save(JobPosting.create(
                        employer,
                        new JobData(
                                DEMO_JOB_TITLE,
                                "Cooking",
                                "A synthetic demo listing for a part-time household cook. Discuss duties and schedule before accepting.",
                                "Prepare a simple lunch and keep the kitchen tidy.",
                                "Bengaluru",
                                "Karnataka",
                                "Indiranagar",
                                "560038",
                                new BigDecimal("16000.00"),
                                new BigDecimal("20000.00"),
                                PaymentFrequency.MONTHLY,
                                LocalTime.of(9, 0),
                                LocalTime.of(14, 0),
                                6,
                                "Sunday",
                                true,
                                false,
                                1,
                                "No formal experience required for this synthetic listing.",
                                LocalDate.now().plusDays(7)),
                        JobStatus.ACTIVE,
                        Instant.now().plusSeconds(30L * 24 * 60 * 60))));

        if (!applications.existsByJob_IdAndWorker_Id(demoJob.getId(), worker.getId())) {
            applications.save(JobApplication.create(demoJob, worker));
        }

        List<IdentityVerificationRequest> history =
                verificationRequests.findByUserAccount_IdOrderByCreatedAtDesc(worker.getId());
        if (history.isEmpty()) {
            verificationRequests.save(IdentityVerificationRequest.submit(
                    worker,
                    SYNTHETIC_REVIEW_PURPOSE,
                    Instant.now()));
            workerProfile.setVerificationStatus(VerificationStatus.PENDING);
            workerProfiles.save(workerProfile);
        }
    }

    private UserAccount account(String phone, String rawPassword, UserRole role) {
        return userAccounts.findByPhoneNumber(phone)
                .map(existing -> {
                    if (existing.getRole() != role) {
                        throw new IllegalStateException("A seeded demo phone is already assigned to another role.");
                    }
                    return existing;
                })
                .orElseGet(() -> userAccounts.save(role == UserRole.ADMIN
                        ? UserAccount.administrator(phone, passwordEncoder.encode(rawPassword))
                        : UserAccount.registered(phone, passwordEncoder.encode(rawPassword), role)));
    }
}
