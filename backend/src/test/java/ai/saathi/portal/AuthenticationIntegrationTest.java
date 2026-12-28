package ai.saathi.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import tools.jackson.databind.json.JsonMapper;

import ai.saathi.portal.dto.EmployerRegistrationRequest;
import ai.saathi.portal.dto.LoginRequest;
import ai.saathi.portal.dto.OtpChallengeRequest;
import ai.saathi.portal.dto.OtpChallengeResponse;
import ai.saathi.portal.dto.OtpVerificationRequest;
import ai.saathi.portal.dto.OtpVerificationResponse;
import ai.saathi.portal.dto.PasswordRecoveryRequest;
import ai.saathi.portal.dto.WorkerRegistrationRequest;
import ai.saathi.portal.entity.OtpPurpose;
import ai.saathi.portal.entity.UserAccount;
import ai.saathi.portal.entity.UserRole;
import ai.saathi.portal.repository.UserAccountRepository;
import ai.saathi.portal.testing.CapturingOtpProvider;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class AuthenticationIntegrationTest {
    private static final AtomicInteger PHONE_COUNTER = new AtomicInteger(1000);
    private static final AtomicInteger ADDRESS_COUNTER = new AtomicInteger(10);

    @Container
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4")
            .withDatabaseName("saathi_auth_test")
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
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private CapturingOtpProvider otpProvider;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void workerRegistrationRequiresVerifiedPhoneAndCreatesWorkerProfile() throws Exception {
        String phone = nextPhone();
        String grant = requestAndVerify(phone, OtpPurpose.WORKER_REGISTRATION);

        mockMvc.perform(post("/api/v1/auth/worker-registrations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new WorkerRegistrationRequest(
                                phone,
                                "StrongPassword123",
                                grant,
                                "Asha Worker",
                                LocalDate.of(1988, 2, 1),
                                "Bengaluru",
                                "Jayanagar",
                                null,
                                null,
                                "Cooking"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("WORKER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.phoneVerified").value(true));

        mockMvc.perform(post("/api/v1/auth/worker-registrations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new WorkerRegistrationRequest(
                                phone,
                                "StrongPassword123",
                                grant,
                                "Asha Worker",
                                LocalDate.of(1988, 2, 1),
                                "Bengaluru",
                                "Jayanagar",
                                null,
                                null,
                                null))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void employerRegistrationCreatesEmployerAccount() throws Exception {
        String phone = nextPhone();
        String grant = requestAndVerify(phone, OtpPurpose.EMPLOYER_REGISTRATION);

        mockMvc.perform(post("/api/v1/auth/employer-registrations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new EmployerRegistrationRequest(
                                phone,
                                "StrongPassword123",
                                grant,
                                "The Rao Household",
                                null,
                                "Mumbai",
                                "Andheri"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("EMPLOYER"))
                .andExpect(jsonPath("$.phoneVerified").value(true));
    }

    @Test
    void otpVerificationReturnsSingleUseGrantAndRejectsIncorrectCode() throws Exception {
        String phone = nextPhone();
        OtpChallengeResponse challenge = requestChallenge(phone, OtpPurpose.WORKER_REGISTRATION);

        String actualCode = otpProvider.codeFor(challenge.challengeId());
        String wrongCode = "000000".equals(actualCode) ? "000001" : "000000";
        mockMvc.perform(post("/api/v1/auth/otp-challenges/{id}/verify", challenge.challengeId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new OtpVerificationRequest(wrongCode))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_REJECTED"));

        String correctCode = otpProvider.codeFor(challenge.challengeId());
        OtpVerificationResponse verified = verify(challenge.challengeId(), correctCode);
        assertThat(verified.verificationGrant()).isNotBlank();
        assertThat(verified.verificationGrant()).doesNotContain(correctCode);

        mockMvc.perform(post("/api/v1/auth/otp-challenges/{id}/verify", challenge.challengeId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new OtpVerificationRequest(correctCode))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void otpChallengeLocksAfterFiveFailedAttempts() throws Exception {
        OtpChallengeResponse challenge = requestChallenge(
                nextPhone(), OtpPurpose.WORKER_REGISTRATION);
        String actualCode = otpProvider.codeFor(challenge.challengeId());
        String wrongCode = "000000".equals(actualCode) ? "000001" : "000000";

        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/v1/auth/otp-challenges/{id}/verify", challenge.challengeId())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(jsonMapper.writeValueAsString(new OtpVerificationRequest(wrongCode))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("OTP_REJECTED"));
        }

        mockMvc.perform(post("/api/v1/auth/otp-challenges/{id}/verify", challenge.challengeId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new OtpVerificationRequest(actualCode))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_REJECTED"));
    }

    @Test
    void expiredOtpCannotBeVerified() throws Exception {
        String phone = nextPhone();
        OtpChallengeResponse challenge = requestChallenge(phone, OtpPurpose.WORKER_REGISTRATION);
        jdbcTemplateUpdateExpired(challenge.challengeId());

        mockMvc.perform(post("/api/v1/auth/otp-challenges/{id}/verify", challenge.challengeId())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new OtpVerificationRequest(
                                otpProvider.codeFor(challenge.challengeId())))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_REJECTED"));
    }

    @Test
    void repeatedOtpRequestsAreThrottledByResendCooldown() throws Exception {
        String phone = nextPhone();
        requestChallenge(phone, OtpPurpose.WORKER_REGISTRATION);

        mockMvc.perform(post("/api/v1/auth/otp-challenges")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new OtpChallengeRequest(phone, OtpPurpose.WORKER_REGISTRATION))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
    }

    @Test
    void workerCanLoginAndReceivesPersistedServerSession() throws Exception {
        String phone = registerWorker();
        MockHttpSession initialSession = new MockHttpSession();
        String oldSessionId = initialSession.getId();
        MvcResult loginWithInitialSession = mockMvc.perform(post("/api/v1/auth/sessions")
                        .session(initialSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new LoginRequest(phone, "StrongPassword123", UserRole.WORKER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("WORKER"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginWithInitialSession.getRequest().getSession(false);
        assertThat(session).isNotNull();
        assertThat(session.getId()).isNotEqualTo(oldSessionId);
        SecurityContext context = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(context.getAuthentication().getCredentials()).isNull();
        assertThat(((ai.saathi.portal.security.PortalPrincipal) context.getAuthentication().getPrincipal())
                .getPassword()).isNull();
        mockMvc.perform(get("/api/v1/auth/session").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("WORKER"));
    }

    @Test
    void invalidLoginReturnsGenericUnauthorizedResponse() throws Exception {
        String phone = registerWorker();

        login(phone, "WrongPassword123", UserRole.WORKER)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid phone number, password, or account role."));
    }

    @Test
    void logoutInvalidatesServerSession() throws Exception {
        String phone = registerWorker();
        MvcResult login = login(phone, "StrongPassword123", UserRole.WORKER)
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mockMvc.perform(delete("/api/v1/auth/session")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/auth/session").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordChangeInvalidatesSessionAndRequiresNewPassword() throws Exception {
        String phone = registerWorker();
        MvcResult login = login(phone, "StrongPassword123", UserRole.WORKER)
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mockMvc.perform(put("/api/v1/auth/password")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"StrongPassword123","newPassword":"FreshPassword456"}
                                """))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/auth/session").session(session))
                .andExpect(status().isUnauthorized());
        login(phone, "StrongPassword123", UserRole.WORKER).andExpect(status().isUnauthorized());
        login(phone, "FreshPassword456", UserRole.WORKER).andExpect(status().isOk());
    }

    @Test
    void accountSuspensionRevokesExistingSession() throws Exception {
        String workerPhone = registerWorker();
        String adminPhone = nextPhone();
        userAccountRepository.save(UserAccount.administrator(
                adminPhone,
                passwordEncoder.encode("AdminPassword456")));

        MockHttpSession workerSession = (MockHttpSession) login(
                        workerPhone, "StrongPassword123", UserRole.WORKER)
                .andReturn()
                .getRequest()
                .getSession(false);
        MockHttpSession adminSession = (MockHttpSession) login(
                        adminPhone, "AdminPassword456", UserRole.ADMIN)
                .andReturn()
                .getRequest()
                .getSession(false);
        UUID workerId = userAccountRepository.findByPhoneNumber(workerPhone).orElseThrow().getId();

        mockMvc.perform(post("/api/v1/admin/users/{userId}/suspension", workerId)
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Repeated policy violations"}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/auth/session").session(workerSession))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("SESSION_EXPIRED"));
    }

    @Test
    void stateChangingRequestsRequireCsrf() throws Exception {
        mockMvc.perform(post("/api/v1/auth/otp-challenges")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new OtpChallengeRequest(nextPhone(), OtpPurpose.WORKER_REGISTRATION))))
                .andExpect(status().isForbidden());
    }

    @Test
    void workerCannotAccessEmployerOnlyEndpoint() throws Exception {
        String phone = registerWorker();
        MockHttpSession session = (MockHttpSession) login(phone, "StrongPassword123", UserRole.WORKER)
                .andReturn()
                .getRequest()
                .getSession(false);

        mockMvc.perform(get("/api/v1/employer/profile").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void employerCannotAccessAdminEndpoint() throws Exception {
        String phone = registerEmployer();
        MockHttpSession session = (MockHttpSession) login(phone, "StrongPassword123", UserRole.EMPLOYER)
                .andReturn()
                .getRequest()
                .getSession(false);

        mockMvc.perform(get("/api/v1/admin/users").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void workerAndEmployerCannotAccessAnyAdministrativeQueues() throws Exception {
        String workerPhone = registerWorker();
        String employerPhone = registerEmployer();
        MockHttpSession workerSession = (MockHttpSession) login(
                        workerPhone, "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        MockHttpSession employerSession = (MockHttpSession) login(
                        employerPhone, "StrongPassword123", UserRole.EMPLOYER)
                .andReturn().getRequest().getSession(false);

        for (MockHttpSession session : new MockHttpSession[] { workerSession, employerSession }) {
            mockMvc.perform(get("/api/v1/admin/statistics").session(session))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/admin/verification-requests").session(session))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/admin/reports").session(session))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/admin/jobs").session(session))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/admin/audit")
                            .param("resourceType", "USER")
                            .param("resourceId", UUID.randomUUID().toString())
                            .session(session))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/api/v1/auth/admin-registrations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCanReviewReportsModerateListingsAndReadAccountHistory() throws Exception {
        String workerPhone = registerWorker();
        String employerPhone = registerEmployer();
        String adminPhone = nextPhone();
        UserAccount admin = userAccountRepository.save(UserAccount.administrator(
                adminPhone, passwordEncoder.encode("AdminPassword456")));
        MockHttpSession workerSession = (MockHttpSession) login(
                        workerPhone, "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        MockHttpSession employerSession = (MockHttpSession) login(
                        employerPhone, "StrongPassword123", UserRole.EMPLOYER)
                .andReturn().getRequest().getSession(false);
        MockHttpSession adminSession = (MockHttpSession) login(
                        adminPhone, "AdminPassword456", UserRole.ADMIN)
                .andReturn().getRequest().getSession(false);
        mockMvc.perform(get("/api/v1/worker/profile").session(adminSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/employer/profile")
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        UUID workerId = userAccountRepository.findByPhoneNumber(workerPhone).orElseThrow().getId();
        UUID employerId = userAccountRepository.findByPhoneNumber(employerPhone).orElseThrow().getId();

        MvcResult created = mockMvc.perform(post("/api/v1/employer/jobs")
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Reported home support role",
                                  "category":"Cleaning",
                                  "description":"Provide regular cleaning and household support for a family.",
                                  "dailyDuties":"Clean shared areas and organize supplies.",
                                  "city":"Bengaluru",
                                  "state":"Karnataka",
                                  "locality":"Jayanagar",
                                  "postalCode":"560041",
                                  "salaryMin":12000,
                                  "salaryMax":15000,
                                  "paymentFrequency":"MONTHLY",
                                  "workStartTime":"09:00",
                                  "workEndTime":"15:00",
                                  "workingDaysPerWeek":6,
                                  "weeklyRestDays":"Sunday",
                                  "foodProvided":false,
                                  "accommodationProvided":false,
                                  "vacancies":1,
                                  "experienceRequirements":"No formal experience required.",
                                  "preferredJoiningDate":"2027-01-15"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        UUID jobId = UUID.fromString(jsonMapper.readTree(created.getResponse().getContentAsByteArray())
                .get("id").asText());

        mockMvc.perform(post("/api/v1/reports")
                        .with(csrf())
                        .session(workerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "category":"SUSPICIOUS_JOB",
                                  "description":"This report does not select a job or account."
                                }
                                """))
                .andExpect(status().isBadRequest());
        MvcResult report = mockMvc.perform(post("/api/v1/reports")
                        .with(csrf())
                        .session(workerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "jobId":"%s",
                                  "category":"SUSPICIOUS_JOB",
                                  "description":"This listing asks applicants to pay a fee before an interview."
                                }
                                """.formatted(jobId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        UUID reportId = UUID.fromString(jsonMapper.readTree(report.getResponse().getContentAsByteArray())
                .get("id").asText());

        mockMvc.perform(get("/api/v1/admin/statistics").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalWorkers").isNumber())
                .andExpect(jsonPath("$.reportedJobs").value(1));
        mockMvc.perform(get("/api/v1/admin/users")
                        .param("search", "Worker Example")
                        .param("role", "WORKER")
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].displayName").value("Worker Example"));
        mockMvc.perform(get("/api/v1/admin/reports").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].subject").value("Reported home support role"))
                .andExpect(jsonPath("$[0].reporterUserId").doesNotExist());
        mockMvc.perform(post("/api/v1/admin/reports/{id}/decision", reportId)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_REVIEW","reason":"Moderator has started examining the evidence."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));
        mockMvc.perform(post("/api/v1/admin/reports/{id}/decision", reportId)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"RESOLVED","reason":"Confirmed policy violation and documented corrective action."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        mockMvc.perform(post("/api/v1/admin/jobs/{id}/moderation", jobId)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action":"REMOVE","reason":"Listing requests prohibited applicant fees.","suspendEmployer":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REMOVED"));
        mockMvc.perform(post("/api/v1/employer/jobs/{id}/status", jobId)
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ACTIVE"}
                                """))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/v1/admin/jobs/{id}/moderation-history", jobId)
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("REMOVE"))
                .andExpect(jsonPath("$[0].administratorUserId").value(admin.getId().toString()));

        mockMvc.perform(post("/api/v1/admin/users/{id}/suspension", workerId)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Repeated verified reports of platform abuse"}
                                """))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/admin/users/{id}/history", workerId)
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].actorUserId").value(admin.getId().toString()));
        mockMvc.perform(post("/api/v1/admin/users/{id}/reinstatement", workerId)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Investigation complete; account restored"}
                                """))
                .andExpect(status().isNoContent());

        assertThat(userAccountRepository.findById(employerId).orElseThrow().getStatus().name())
                .isEqualTo("ACTIVE");
    }

    @Test
    void anonymousAccessToPrivateEndpointIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/worker/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void passwordRecoveryUsesOneTimeOtpGrantAndAllowsNewPasswordLogin() throws Exception {
        String phone = registerWorker();
        String grant = requestAndVerify(phone, OtpPurpose.PASSWORD_RECOVERY);

        mockMvc.perform(post("/api/v1/auth/password-recovery")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new PasswordRecoveryRequest(grant, "AnotherPassword123"))))
                .andExpect(status().isNoContent());

        login(phone, "StrongPassword123", UserRole.WORKER).andExpect(status().isUnauthorized());
        login(phone, "AnotherPassword123", UserRole.WORKER).andExpect(status().isOk());
    }

    @Test
    void roleMismatchDoesNotCreateSession() throws Exception {
        String phone = registerWorker();

        login(phone, "StrongPassword123", UserRole.EMPLOYER)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void workerCanUpdateOwnProfileAndPublicProjectionOmitsPrivateFields() throws Exception {
        String phone = registerWorker();
        MockHttpSession session = (MockHttpSession) login(phone, "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);

        MvcResult before = mockMvc.perform(get("/api/v1/worker/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneVerified").value(true))
                .andReturn();
        UUID workerProfileId = UUID.fromString(jsonMapper.readTree(before.getResponse().getContentAsByteArray())
                .get("id").asText());

        mockMvc.perform(put("/api/v1/worker/profile")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName":"Asha Updated",
                                  "dateOfBirth":"1987-04-12",
                                  "gender":null,
                                  "city":"Bengaluru",
                                  "locality":"Jayanagar",
                                  "state":"Karnataka",
                                  "postalCode":"560041",
                                  "preferredSalaryMin":15000,
                                  "preferredSalaryMax":22000,
                                  "expectedSalary":18000,
                                  "paymentFrequency":"MONTHLY",
                                  "experienceYears":4.5,
                                  "experienceSummary":"Experienced household worker",
                                  "skillsSummary":"Meal preparation",
                                  "workingHours":"Mornings",
                                  "availability":"IMMEDIATELY",
                                  "visibility":"VISIBLE_TO_EMPLOYERS",
                                  "workCategories":["Cleaning","Cooking"],
                                  "skills":["Laundry"],
                                  "languages":["Kannada","Hindi"],
                                  "preferredLocations":[{"city":"Bengaluru","locality":"Jayanagar","state":"Karnataka","postalCode":"560041"}]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Asha Updated"))
                .andExpect(jsonPath("$.workCategories[0]").value("Cleaning"))
                .andExpect(jsonPath("$.completionPercentage").value(100));

        MvcResult employerLogin = login(registerEmployer(), "StrongPassword123", UserRole.EMPLOYER)
                .andReturn();
        MockHttpSession employerSession = (MockHttpSession) employerLogin.getRequest().getSession(false);
        MvcResult publicProfile = mockMvc.perform(get("/api/v1/public/profiles/workers/{id}", workerProfileId)
                        .session(employerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Asha Updated"))
                .andExpect(jsonPath("$.phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.dateOfBirth").doesNotExist())
                .andExpect(jsonPath("$.postalCode").doesNotExist())
                .andReturn();
        assertThat(publicProfile.getResponse().getContentAsString()).doesNotContain(phone);
    }

    @Test
    void missingWorkerProfileCanBeCreatedOnceThroughTheOwnerEndpoint() throws Exception {
        String phone = registerWorker();
        MockHttpSession session = (MockHttpSession) login(phone, "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        MvcResult existing = mockMvc.perform(get("/api/v1/worker/profile").session(session))
                .andExpect(status().isOk())
                .andReturn();
        UUID userId = UUID.fromString(jsonMapper.readTree(existing.getResponse().getContentAsByteArray())
                .get("userId").asText());
        jdbcTemplate.update(
                "DELETE FROM worker_profiles WHERE user_id = UNHEX(REPLACE(?, '-', ''))",
                userId.toString());

        String payload = """
                {
                  "fullName":"Created Worker",
                  "dateOfBirth":"1987-04-12",
                  "city":"Bengaluru",
                  "locality":"Jayanagar",
                  "state":"Karnataka",
                  "postalCode":"560041",
                  "visibility":"PRIVATE",
                  "workCategories":["Cleaning"],
                  "skills":[],
                  "languages":[],
                  "preferredLocations":[]
                }
                """;
        mockMvc.perform(post("/api/v1/worker/profile")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Created Worker"));
        mockMvc.perform(post("/api/v1/worker/profile")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict());
    }

    @Test
    void phoneOtpWorkflowIsSeparateAndBoundToTheAuthenticatedAccount() throws Exception {
        String phone = registerWorker();
        MockHttpSession session = (MockHttpSession) login(phone, "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        MvcResult challengeResult = mockMvc.perform(post("/api/v1/phone-verification/challenges")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new ai.saathi.portal.dto.PhoneVerificationRequest(phone))))
                .andExpect(status().isOk())
                .andReturn();
        UUID challengeId = UUID.fromString(jsonMapper.readTree(challengeResult.getResponse().getContentAsByteArray())
                .get("challengeId").asText());
        String otp = otpProvider.codeFor(challengeId);
        mockMvc.perform(post("/api/v1/auth/otp-challenges/{id}/verify", challengeId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new OtpVerificationRequest(otp))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/phone-verification/challenges/{id}/verify", challengeId)
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new OtpVerificationRequest(otp))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNumber").value(phone))
                .andExpect(jsonPath("$.verified").value(true));

        mockMvc.perform(post("/api/v1/phone-verification/challenges")
                        .with(csrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNumber":"+15550001111"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void employerCanEditPrivateAddressButPublicProjectionNeverReturnsIt() throws Exception {
        String employerPhone = registerEmployer();
        MockHttpSession employerSession = (MockHttpSession) login(
                        employerPhone, "StrongPassword123", UserRole.EMPLOYER)
                .andReturn().getRequest().getSession(false);

        MvcResult profileBefore = mockMvc.perform(get("/api/v1/employer/profile").session(employerSession))
                .andExpect(status().isOk())
                .andReturn();
        UUID userId = UUID.fromString(jsonMapper.readTree(profileBefore.getResponse().getContentAsByteArray())
                .get("userId").asText());

        MvcResult updated = mockMvc.perform(put("/api/v1/employer/profile")
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName":"Household Example",
                                  "email":"household@example.test",
                                  "description":"A respectful home",
                                  "residentialAddress":"99 Private Lane, Apt 7",
                                  "city":"Mumbai",
                                  "locality":"Andheri",
                                  "state":"Maharashtra",
                                  "postalCode":"400053",
                                  "propertyType":"APARTMENT",
                                  "visibility":"PUBLIC"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.residentialAddress").value("99 Private Lane, Apt 7"))
                .andReturn();
        UUID profileId = UUID.fromString(jsonMapper.readTree(updated.getResponse().getContentAsByteArray())
                .get("id").asText());

        MockHttpSession workerSession = (MockHttpSession) login(
                        registerWorker(), "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        mockMvc.perform(get("/api/v1/public/profiles/employers/{id}", profileId).session(workerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Household Example"))
                .andExpect(jsonPath("$.residentialAddress").doesNotExist())
                .andExpect(jsonPath("$.phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.postalCode").doesNotExist());

        mockMvc.perform(put("/api/v1/employer/profile")
                        .with(csrf())
                        .session(workerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updated.getResponse().getContentAsString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void employerCanManageOwnedJobsAndPublicListingKeepsPrivateProfileDataSeparate() throws Exception {
        String employerPhone = registerEmployer();
        MockHttpSession employerSession = (MockHttpSession) login(
                        employerPhone, "StrongPassword123", UserRole.EMPLOYER)
                .andReturn().getRequest().getSession(false);
        String jobJson = """
                {
                  "title":"Morning household cook",
                  "category":"Cooking",
                  "description":"Prepare daily meals and maintain an orderly, welcoming kitchen for the household.",
                  "dailyDuties":"Prepare breakfast and lunch. Clean the cooking area after each meal.",
                  "city":"Bengaluru",
                  "state":"Karnataka",
                  "locality":"Indiranagar",
                  "postalCode":"560038",
                  "salaryMin":18000,
                  "salaryMax":22000,
                  "paymentFrequency":"MONTHLY",
                  "workStartTime":"08:00",
                  "workEndTime":"14:00",
                  "workingDaysPerWeek":6,
                  "weeklyRestDays":"Sunday",
                  "foodProvided":true,
                  "accommodationProvided":false,
                  "vacancies":1,
                  "experienceRequirements":"One year of cooking experience preferred.",
                  "preferredJoiningDate":"2027-01-15"
                }
                """;
        MvcResult created = mockMvc.perform(post("/api/v1/employer/jobs")
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();
        UUID jobId = UUID.fromString(jsonMapper.readTree(created.getResponse().getContentAsByteArray())
                .get("id").asText());

        mockMvc.perform(get("/api/v1/jobs").param("city", "Bengaluru"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        MvcResult published = mockMvc.perform(post("/api/v1/employer/jobs/{id}/publication", jobId)
                        .with(csrf())
                        .session(employerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        String initialExpiry = jsonMapper.readTree(published.getResponse().getContentAsByteArray())
                .get("expiresAt").asText();
        mockMvc.perform(post("/api/v1/employer/jobs/{id}/status", jobId)
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAUSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));
        MvcResult reopened = mockMvc.perform(post("/api/v1/employer/jobs/{id}/publication", jobId)
                        .with(csrf())
                        .session(employerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();
        String renewedExpiry = jsonMapper.readTree(reopened.getResponse().getContentAsByteArray())
                .get("expiresAt").asText();
        org.assertj.core.api.Assertions.assertThat(renewedExpiry).isNotEqualTo(initialExpiry);
        mockMvc.perform(get("/api/v1/jobs/{id}", jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Morning household cook"))
                .andExpect(jsonPath("$.locality").value("Indiranagar"))
                .andExpect(jsonPath("$.dailyDuties").exists())
                .andExpect(jsonPath("$.residentialAddress").doesNotExist())
                .andExpect(jsonPath("$.employerPhoneNumber").doesNotExist());
        mockMvc.perform(get("/api/v1/jobs")
                        .param("city", "Bengaluru")
                        .param("locality", "Indiranagar")
                        .param("postalCode", "560038")
                        .param("salaryMin", "20000")
                        .param("paymentFrequency", "MONTHLY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(jobId.toString()));

        MockHttpSession workerSession = (MockHttpSession) login(
                        registerWorker(), "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        MvcResult applicationResult = mockMvc.perform(post("/api/v1/jobs/{id}/applications", jobId)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        UUID applicationId = UUID.fromString(jsonMapper.readTree(
                applicationResult.getResponse().getContentAsByteArray()).get("id").asText());
        mockMvc.perform(post("/api/v1/jobs/{id}/applications", jobId)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/v1/worker/applications/{id}", applicationId)
                        .session(workerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.history[0].status").value("PENDING"))
                .andExpect(jsonPath("$.job.residentialAddress").doesNotExist());
        mockMvc.perform(put("/api/v1/worker/saved-jobs/{id}", jobId)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/worker/saved-jobs").session(workerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(jobId.toString()));
        mockMvc.perform(delete("/api/v1/worker/saved-jobs/{id}", jobId)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/worker/saved-jobs").session(workerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/api/v1/employer/jobs/{id}/applications", jobId)
                        .session(employerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].workerName").value("Worker Example"))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].workerPhoneNumber").doesNotExist());
        mockMvc.perform(get("/api/v1/employer/jobs/{jobId}/applications/{applicationId}", jobId, applicationId)
                        .session(employerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workerName").value("Worker Example"))
                .andExpect(jsonPath("$.identityVerificationStatus").value("NOT_SUBMITTED"))
                .andExpect(jsonPath("$.dateOfBirth").doesNotExist())
                .andExpect(jsonPath("$.postalCode").doesNotExist())
                .andExpect(jsonPath("$.phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.residentialAddress").doesNotExist());
        mockMvc.perform(post("/api/v1/employer/jobs")
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobJson))
                .andExpect(status().isConflict());
        mockMvc.perform(patch("/api/v1/employer/jobs/{jobId}/applications/{applicationId}", jobId, applicationId)
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHORTLISTED\",\"note\":\"Invite for a conversation\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHORTLISTED"))
                .andExpect(jsonPath("$.statusChangedAt").exists());
        mockMvc.perform(post("/api/v1/worker/applications/{id}/withdraw", applicationId)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WITHDRAWN"));
        mockMvc.perform(get("/api/v1/worker/applications/{id}", applicationId)
                        .session(workerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.history.length()").value(3))
                .andExpect(jsonPath("$.history[2].status").value("WITHDRAWN"));
        mockMvc.perform(post("/api/v1/jobs/{id}/applications", jobId)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isConflict());

        String secondWorkerPhone = registerWorker();
        MockHttpSession secondWorkerSession = (MockHttpSession) login(
                        secondWorkerPhone, "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        MvcResult secondApplication = mockMvc.perform(post("/api/v1/jobs/{id}/applications", jobId)
                        .with(csrf())
                        .session(secondWorkerSession))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        UUID secondApplicationId = UUID.fromString(jsonMapper.readTree(
                secondApplication.getResponse().getContentAsByteArray()).get("id").asText());
        mockMvc.perform(patch("/api/v1/employer/jobs/{jobId}/applications/{applicationId}", jobId, secondApplicationId)
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        String thirdWorkerPhone = registerWorker();
        MockHttpSession thirdWorkerSession = (MockHttpSession) login(
                        thirdWorkerPhone, "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        MvcResult thirdApplication = mockMvc.perform(post("/api/v1/jobs/{id}/applications", jobId)
                        .with(csrf())
                        .session(thirdWorkerSession))
                .andExpect(status().isCreated())
                .andReturn();
        UUID thirdApplicationId = UUID.fromString(jsonMapper.readTree(
                thirdApplication.getResponse().getContentAsByteArray()).get("id").asText());
        mockMvc.perform(patch("/api/v1/employer/jobs/{jobId}/applications/{applicationId}", jobId, thirdApplicationId)
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACCEPTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        mockMvc.perform(get("/api/v1/employer/jobs/{id}", jobId).session(employerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FILLED"));
        mockMvc.perform(post("/api/v1/jobs/{id}/applications", jobId)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/worker/applications/{id}", applicationId)
                        .session(secondWorkerSession))
                .andExpect(status().isNotFound());

        String otherEmployerPhone = registerEmployer();
        MockHttpSession otherSession = (MockHttpSession) login(
                        otherEmployerPhone, "StrongPassword123", UserRole.EMPLOYER)
                .andReturn().getRequest().getSession(false);
        mockMvc.perform(get("/api/v1/employer/jobs/{id}", jobId).session(otherSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/employer/jobs/{jobId}/applications/{applicationId}", jobId, applicationId)
                        .session(otherSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void expiredJobsRejectApplicationsAndCannotBeSaved() throws Exception {
        String employerPhone = registerEmployer();
        MockHttpSession employerSession = (MockHttpSession) login(
                        employerPhone, "StrongPassword123", UserRole.EMPLOYER)
                .andReturn().getRequest().getSession(false);
        MvcResult created = mockMvc.perform(post("/api/v1/employer/jobs")
                        .with(csrf())
                        .session(employerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Expired household helper role",
                                  "category":"Cleaning",
                                  "description":"Support the household with regular cleaning and upkeep.",
                                  "dailyDuties":"Sweep, mop, and tidy shared areas.",
                                  "city":"Bengaluru",
                                  "state":"Karnataka",
                                  "locality":"Jayanagar",
                                  "postalCode":"560041",
                                  "salaryMin":12000,
                                  "salaryMax":15000,
                                  "paymentFrequency":"MONTHLY",
                                  "workStartTime":"09:00",
                                  "workEndTime":"15:00",
                                  "workingDaysPerWeek":6,
                                  "weeklyRestDays":"Sunday",
                                  "foodProvided":false,
                                  "accommodationProvided":false,
                                  "vacancies":1,
                                  "experienceRequirements":"No formal experience required.",
                                  "preferredJoiningDate":"2027-01-15"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        UUID jobId = UUID.fromString(jsonMapper.readTree(created.getResponse().getContentAsByteArray())
                .get("id").asText());
        mockMvc.perform(post("/api/v1/employer/jobs/{id}/publication", jobId)
                        .with(csrf())
                        .session(employerSession))
                .andExpect(status().isOk());
        jdbcTemplate.update(
                "UPDATE jobs SET expires_at = DATE_SUB(NOW(6), INTERVAL 1 SECOND) WHERE id = UNHEX(REPLACE(?, '-', ''))",
                jobId.toString());

        MockHttpSession workerSession = (MockHttpSession) login(
                        registerWorker(), "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        mockMvc.perform(post("/api/v1/jobs/{id}/applications", jobId)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/worker/saved-jobs/{id}", jobId)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void identityEvidenceIsPrivateShortLivedAndOneUse() throws Exception {
        String workerPhone = registerWorker();
        MockHttpSession workerSession = (MockHttpSession) login(
                        workerPhone, "StrongPassword123", UserRole.WORKER)
                .andReturn().getRequest().getSession(false);
        MvcResult request = mockMvc.perform(post("/api/v1/identity-verifications")
                        .with(csrf())
                        .session(workerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"purpose":"Confirm identity for safer hiring","consent":true}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        UUID requestId = UUID.fromString(jsonMapper.readTree(request.getResponse().getContentAsByteArray())
                .get("id").asText());
        UUID verificationUserId = userAccountRepository.findByPhoneNumber(workerPhone).orElseThrow().getId();
        MockMultipartFile pdf = new MockMultipartFile(
                "file",
                "evidence.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "%PDF-1.7 private evidence".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        MvcResult evidence = mockMvc.perform(multipart("/api/v1/identity-verifications/{id}/evidence", requestId)
                        .file(pdf)
                        .with(csrf())
                        .session(workerSession))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andReturn();
        UUID evidenceId = UUID.fromString(jsonMapper.readTree(evidence.getResponse().getContentAsByteArray())
                .get("id").asText());

        String adminPhone = nextPhone();
        UserAccount admin = userAccountRepository.save(UserAccount.administrator(
                adminPhone,
                passwordEncoder.encode("StrongPassword123")));
        MockHttpSession adminSession = (MockHttpSession) login(
                        adminPhone, "StrongPassword123", UserRole.ADMIN)
                .andReturn().getRequest().getSession(false);
        MvcResult linkResponse = mockMvc.perform(post(
                                "/api/v1/admin/verification-requests/evidence/{id}/access-link", evidenceId)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Review document for submitted request"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String path = jsonMapper.readTree(linkResponse.getResponse().getContentAsByteArray())
                .get("accessPath").asText();
        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Content-Type-Options", "nosniff"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .bytes("%PDF-1.7 private evidence".getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
        mockMvc.perform(get(path)).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/admin/verification-requests/{id}/decision", requestId)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"VERIFIED","reason":"Document details match the submitted request"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"));

        MvcResult secondRequest = mockMvc.perform(post("/api/v1/identity-verifications")
                        .with(csrf())
                        .session(workerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"purpose":"A second review request","consent":true}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        UUID secondRequestId = UUID.fromString(jsonMapper.readTree(
                        secondRequest.getResponse().getContentAsByteArray())
                .get("id").asText());
        mockMvc.perform(post("/api/v1/admin/verification-requests/{id}/decision", secondRequestId)
                        .with(csrf())
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"REJECTED","reason":"Please provide clearer supporting evidence"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mockMvc.perform(get("/api/v1/admin/verification-requests/history/{userId}", verificationUserId)
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].reviewerUserId").value(admin.getId().toString()));
        mockMvc.perform(get("/api/v1/admin/audit")
                        .param("resourceType", "VERIFICATION_REQUEST")
                        .param("resourceId", requestId.toString())
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventType").value("VERIFICATION_VERIFIED"))
                .andExpect(jsonPath("$[1].eventType").value("VERIFICATION_EVIDENCE_OPENED"));
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
    }

    private String registerWorker() throws Exception {
        String phone = nextPhone();
        String grant = requestAndVerify(phone, OtpPurpose.WORKER_REGISTRATION);
        mockMvc.perform(post("/api/v1/auth/worker-registrations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new WorkerRegistrationRequest(
                                phone,
                                "StrongPassword123",
                                grant,
                                "Worker Example",
                                LocalDate.of(1987, 4, 12),
                                "Bengaluru",
                                "Jayanagar",
                                null,
                                null,
                                null))))
                .andExpect(status().isCreated());
        return phone;
    }

    private String registerEmployer() throws Exception {
        String phone = nextPhone();
        String grant = requestAndVerify(phone, OtpPurpose.EMPLOYER_REGISTRATION);
        mockMvc.perform(post("/api/v1/auth/employer-registrations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new EmployerRegistrationRequest(
                                phone,
                                "StrongPassword123",
                                grant,
                                "Employer Example",
                                null,
                                "Mumbai",
                                "Andheri"))))
                .andExpect(status().isCreated());
        return phone;
    }

    private String requestAndVerify(String phone, OtpPurpose purpose) throws Exception {
        OtpChallengeResponse challenge = requestChallenge(phone, purpose);
        return verify(challenge.challengeId(), otpProvider.codeFor(challenge.challengeId())).verificationGrant();
    }

    private OtpChallengeResponse requestChallenge(String phone, OtpPurpose purpose) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/otp-challenges")
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr(nextRemoteAddress());
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new OtpChallengeRequest(phone, purpose))))
                .andExpect(status().isCreated())
                .andReturn();
        return jsonMapper.readValue(result.getResponse().getContentAsByteArray(), OtpChallengeResponse.class);
    }

    private OtpVerificationResponse verify(UUID challengeId, String code) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/otp-challenges/{id}/verify", challengeId)
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr(nextRemoteAddress());
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new OtpVerificationRequest(code))))
                .andExpect(status().isOk())
                .andReturn();
        return jsonMapper.readValue(result.getResponse().getContentAsByteArray(), OtpVerificationResponse.class);
    }

    private String nextRemoteAddress() {
        int value = ADDRESS_COUNTER.getAndIncrement();
        return "10." + ((value / 65_536) % 256) + "." + ((value / 256) % 256) + "." + (value % 256);
    }

    private org.springframework.test.web.servlet.ResultActions login(
            String phone,
            String password,
            UserRole role) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/sessions")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(new LoginRequest(phone, password, role))));
    }

    private void jdbcTemplateUpdateExpired(UUID challengeId) {
        jdbcTemplate.update(
                "UPDATE otp_challenges SET expires_at = '2000-01-01 00:00:00' " +
                        "WHERE id = UNHEX(REPLACE(?, '-', ''))",
                challengeId.toString());
    }

    private static String nextPhone() {
        return "+1555123%04d".formatted(PHONE_COUNTER.incrementAndGet());
    }
}
