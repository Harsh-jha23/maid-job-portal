package ai.saathi.portal.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Duration;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "jobs", indexes = {
        @Index(name = "idx_jobs_status_expiry_created", columnList = "status,expires_at,created_at"),
        @Index(name = "idx_jobs_city_locality", columnList = "city,locality"),
        @Index(name = "idx_jobs_postal_code", columnList = "postal_code"),
        @Index(name = "idx_jobs_category", columnList = "category"),
        @Index(name = "idx_jobs_salary", columnList = "salary_min,salary_max"),
        @Index(name = "idx_jobs_frequency", columnList = "payment_frequency"),
        @Index(name = "idx_jobs_working_hours", columnList = "working_hours_minutes"),
        @Index(name = "idx_jobs_employer_status_created", columnList = "employer_user_id,status,created_at"),
        @Index(name = "idx_jobs_duplicate_guard", columnList = "employer_user_id,title,city,locality,status")
})
public class JobPosting extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", columnDefinition = "BINARY(16)", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employer_user_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_jobs_employer"))
    private UserAccount employer;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 80)
    private String category;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "daily_duties", nullable = false, columnDefinition = "TEXT")
    private String dailyDuties;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(nullable = false, length = 100)
    private String state;

    @Column(nullable = false, length = 100)
    private String locality;

    @Column(name = "postal_code", nullable = false, length = 6)
    private String postalCode;

    @Column(name = "salary_min", nullable = false, precision = 12, scale = 2)
    private BigDecimal salaryMin;

    @Column(name = "salary_max", nullable = false, precision = 12, scale = 2)
    private BigDecimal salaryMax;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_frequency", nullable = false, length = 16)
    private PaymentFrequency paymentFrequency;

    @Column(name = "work_start_time", nullable = false)
    private LocalTime workStartTime;

    @Column(name = "work_end_time", nullable = false)
    private LocalTime workEndTime;

    @Column(name = "working_hours_minutes", nullable = false)
    private int workingHoursMinutes;

    @Column(name = "working_days_per_week", nullable = false)
    private int workingDaysPerWeek;

    @Column(name = "weekly_rest_days", nullable = false, length = 100)
    private String weeklyRestDays;

    @Column(name = "food_provided", nullable = false)
    private boolean foodProvided;

    @Column(name = "accommodation_provided", nullable = false)
    private boolean accommodationProvided;

    @Column(nullable = false)
    private int vacancies;

    @Column(name = "experience_requirements", nullable = false, length = 1000)
    private String experienceRequirements;

    @Column(name = "preferred_joining_date", nullable = false)
    private LocalDate preferredJoiningDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private JobStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected JobPosting() {
    }

    public static JobPosting create(UserAccount employer, JobData data, JobStatus status, Instant expiresAt) {
        JobPosting job = new JobPosting();
        job.employer = employer;
        job.update(data);
        job.status = status;
        job.expiresAt = expiresAt;
        return job;
    }

    public void update(JobData data) {
        title = data.title();
        category = data.category();
        description = data.description();
        dailyDuties = data.dailyDuties();
        city = data.city();
        state = data.state();
        locality = data.locality();
        postalCode = data.postalCode();
        salaryMin = data.salaryMin();
        salaryMax = data.salaryMax();
        paymentFrequency = data.paymentFrequency();
        workStartTime = data.workStartTime();
        workEndTime = data.workEndTime();
        workingHoursMinutes = (int) Duration.between(workStartTime, workEndTime).toMinutes();
        workingDaysPerWeek = data.workingDaysPerWeek();
        weeklyRestDays = data.weeklyRestDays();
        foodProvided = data.foodProvided();
        accommodationProvided = data.accommodationProvided();
        vacancies = data.vacancies();
        experienceRequirements = data.experienceRequirements();
        preferredJoiningDate = data.preferredJoiningDate();
    }

    public void changeStatus(JobStatus status) {
        this.status = status;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public UUID getId() { return id; }
    public UserAccount getEmployer() { return employer; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getDailyDuties() { return dailyDuties; }
    public String getCity() { return city; }
    public String getState() { return state; }
    public String getLocality() { return locality; }
    public String getPostalCode() { return postalCode; }
    public BigDecimal getSalaryMin() { return salaryMin; }
    public BigDecimal getSalaryMax() { return salaryMax; }
    public PaymentFrequency getPaymentFrequency() { return paymentFrequency; }
    public LocalTime getWorkStartTime() { return workStartTime; }
    public LocalTime getWorkEndTime() { return workEndTime; }
    public int getWorkingHoursMinutes() { return workingHoursMinutes; }
    public int getWorkingDaysPerWeek() { return workingDaysPerWeek; }
    public String getWeeklyRestDays() { return weeklyRestDays; }
    public boolean isFoodProvided() { return foodProvided; }
    public boolean isAccommodationProvided() { return accommodationProvided; }
    public int getVacancies() { return vacancies; }
    public String getExperienceRequirements() { return experienceRequirements; }
    public LocalDate getPreferredJoiningDate() { return preferredJoiningDate; }
    public JobStatus getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isExpired(Instant now) { return !expiresAt.isAfter(now); }
}
