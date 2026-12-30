package ai.saathi.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class BackendMySqlIntegrationTest {
    @Container
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4")
            .withDatabaseName("saathi_test")
            .withUsername("saathi_test")
            .withPassword("saathi_test_password");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void flywayCreatesTablesAndSearchIndexesInMySql() {
        Integer successfulMigrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE",
                Integer.class);
        Integer profileTables = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN ('user_accounts', 'worker_profiles', 'employer_profiles')
                """,
                Integer.class);
        Integer phoneIndex = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics " +
                        "WHERE table_schema = DATABASE() AND table_name = 'user_accounts' " +
                        "AND index_name = 'uk_user_accounts_phone_number'",
                Integer.class);

        assertThat(successfulMigrations).isEqualTo(7);
        assertThat(profileTables).isEqualTo(3);
        assertThat(phoneIndex).isEqualTo(1);
        Integer jobTables = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN ('jobs', 'job_applications')
                """,
                Integer.class);
        Integer locationSalaryIndex = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'jobs'
                  AND index_name IN ('idx_jobs_city_locality', 'idx_jobs_salary', 'idx_jobs_postal_code')
                """,
                Integer.class);
        assertThat(jobTables).isEqualTo(2);
        assertThat(locationSalaryIndex).isEqualTo(3);
        Integer applicationManagementTables = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN ('job_application_status_history', 'saved_jobs')
                """,
                Integer.class);
        assertThat(applicationManagementTables).isEqualTo(2);
        Integer securityTables = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name IN (
                    'otp_challenges',
                    'otp_verification_grants',
                    'security_rate_limit_events',
                    'account_status_events'
                  )
                """,
                Integer.class);
        assertThat(securityTables).isEqualTo(4);
    }

    @Test
    void mysqlJobSearchFiltersByLocationAndSalaryAndReturnsPagedResults() throws Exception {
        UUID employerId = UUID.randomUUID();
        UUID bengaluruJobId = UUID.randomUUID();
        UUID mysuruJobId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO user_accounts
                  (id, phone_number, password_hash, role, status, phone_verified, credential_version, created_at, updated_at)
                VALUES (UNHEX(REPLACE(?, '-', '')), ?, 'test-hash', 'EMPLOYER', 'ACTIVE', TRUE, 0, NOW(6), NOW(6))
                """, employerId.toString(), "+919876500001");
        jdbcTemplate.update("""
                INSERT INTO employer_profiles
                  (id, user_id, display_name, description, city, locality, created_at, updated_at)
                VALUES (UNHEX(REPLACE(?, '-', '')), UNHEX(REPLACE(?, '-', '')), 'Bengaluru Family', NULL,
                        'Bengaluru', 'Indiranagar', NOW(6), NOW(6))
                """, UUID.randomUUID().toString(), employerId.toString());
        insertOpenJob(bengaluruJobId, employerId, "Morning cook", "Cooking", "Bengaluru", "Indiranagar",
                "560038", "18000.00", "20000.00");
        insertOpenJob(mysuruJobId, employerId, "Home cleaner", "Cleaning", "Mysuru", "Vijayanagar",
                "570017", "12000.00", "14000.00");

        mockMvc.perform(get("/api/v1/jobs")
                        .param("city", "Bengaluru")
                        .param("postalCode", "560038")
                        .param("salaryMin", "15000")
                        .param("category", "Cooking")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bengaluruJobId.toString()))
                .andExpect(jsonPath("$.content[0].locality").value("Indiranagar"))
                .andExpect(jsonPath("$.content[0].salaryMin").value(18000));

        mockMvc.perform(get("/api/v1/jobs")
                        .param("city", "Bengaluru")
                        .param("locality", "Indiranagar")
                        .param("postalCode", "560038")
                        .param("salaryMin", "20000")
                        .param("paymentFrequency", "MONTHLY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/v1/jobs")
                        .param("city", "Bengaluru")
                        .param("salaryMax", "15000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private void insertOpenJob(
            UUID jobId, UUID employerId, String title, String category, String city,
            String locality, String postalCode, String salaryMin, String salaryMax) {
        jdbcTemplate.update("""
                INSERT INTO jobs
                  (id, employer_user_id, title, category, description, daily_duties, city, state, locality,
                   postal_code, salary_min, salary_max, payment_frequency, work_start_time, work_end_time,
                   working_hours_minutes, working_days_per_week, weekly_rest_days, food_provided,
                   accommodation_provided, vacancies, experience_requirements, preferred_joining_date,
                   status, expires_at, created_at, updated_at)
                VALUES
                  (UNHEX(REPLACE(?, '-', '')), UNHEX(REPLACE(?, '-', '')), ?, ?, ?, ?, ?, 'Karnataka', ?,
                   ?, ?, ?, 'MONTHLY', '08:00:00', '14:00:00', 360, 6, 'Sunday', TRUE,
                   FALSE, 1, 'No prior experience required', ?, 'ACTIVE', DATE_ADD(NOW(6), INTERVAL 20 DAY),
                   NOW(6), NOW(6))
                """,
                jobId.toString(), employerId.toString(), title, category,
                "A complete job description for the household role and expectations.",
                "Prepare food and keep the kitchen clean.", city, locality, postalCode,
                new BigDecimal(salaryMin), new BigDecimal(salaryMax), LocalDate.now().plusDays(5));
    }

    @Test
    void healthEndpointsExposeStatusWithoutSensitiveDatabaseDetails() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("saathi-backend"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Cache-Control", "private, no-store, max-age=0"));

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("saathi_test_password"))));
    }

    @Test
    void apiDocumentationIsAvailableInTestProfile() throws Exception {
        mockMvc.perform(get("/api-docs/openapi.yaml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/yaml"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("openapi: 3.1.0")));
    }

    @Test
    void unauthenticatedPrivateEndpointReturnsConsistentJsonError() throws Exception {
        mockMvc.perform(get("/api/v1/worker/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.requestId").isNotEmpty());
    }
}
