package ai.saathi.portal;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.json.JsonMapper;

import ai.saathi.portal.config.DemoDataInitializer;

@SpringBootTest(properties = {
        "app.demo.seed-enabled=true"
})
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class DemoDeploymentIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void seededDemoAccountsCanUseWorkerEmployerAndRestrictedAdminJourneys() throws Exception {
        MockHttpSession worker = login(
                DemoDataInitializer.WORKER_PHONE,
                DemoDataInitializer.WORKER_PASSWORD,
                "WORKER");
        mockMvc.perform(get("/api/v1/worker/profile").session(worker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Demo Worker"))
                .andExpect(header().string("Cache-Control", "private, no-store, max-age=0"));
        mockMvc.perform(get("/api/v1/worker/applications").session(worker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Demo household cook and helper"));
        mockMvc.perform(get("/api/v1/jobs").param("city", "Bengaluru"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Demo household cook and helper"));

        MockHttpSession employer = login(
                DemoDataInitializer.EMPLOYER_PHONE,
                DemoDataInitializer.EMPLOYER_PASSWORD,
                "EMPLOYER");
        MvcResult seededJobs = mockMvc.perform(get("/api/v1/employer/jobs").session(employer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Demo household cook and helper"))
                .andReturn();
        String seededJobId = jsonMapper.readTree(seededJobs.getResponse().getContentAsByteArray())
                .get(0).get("id").asText();
        mockMvc.perform(get("/api/v1/employer/jobs/{jobId}/applications", seededJobId)
                        .session(employer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].workerName").value("Demo Worker"));
        MvcResult createdJob = mockMvc.perform(post("/api/v1/employer/jobs")
                        .session(employer)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Demo posted evening helper",
                                  "category":"Cleaning",
                                  "description":"A synthetic job created during the demo.",
                                  "dailyDuties":"Tidy shared rooms and prepare vegetables.",
                                  "city":"Bengaluru",
                                  "state":"Karnataka",
                                  "locality":"Indiranagar",
                                  "postalCode":"560038",
                                  "salaryMin":14000,
                                  "salaryMax":18000,
                                  "paymentFrequency":"MONTHLY",
                                  "workStartTime":"15:00",
                                  "workEndTime":"19:00",
                                  "workingDaysPerWeek":6,
                                  "weeklyRestDays":"Sunday",
                                  "foodProvided":false,
                                  "accommodationProvided":false,
                                  "vacancies":1,
                                  "experienceRequirements":"No formal experience required.",
                                  "preferredJoiningDate":"%s"
                                }
                                """.formatted(LocalDate.now().plusDays(5))))
                .andExpect(status().isCreated())
                .andReturn();
        String jobId = jsonMapper.readTree(createdJob.getResponse().getContentAsByteArray())
                .get("id").asText();
        mockMvc.perform(post("/api/v1/employer/jobs/{jobId}/publication", jobId)
                        .session(employer)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        MockHttpSession admin = login(
                DemoDataInitializer.ADMIN_PHONE,
                DemoDataInitializer.ADMIN_PASSWORD,
                "ADMIN");
        mockMvc.perform(get("/api/v1/admin/statistics").session(admin))
                .andExpect(status().isOk());
        MvcResult pendingVerification = mockMvc.perform(get("/api/v1/admin/verification-requests")
                        .session(admin)
                        .param("role", "WORKER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].purpose").value(containsString("DEMO ONLY")))
                .andExpect(jsonPath("$[0].purpose").value(containsString("No identity documents were collected")))
                .andReturn();
        String verificationId = jsonMapper.readTree(pendingVerification.getResponse().getContentAsByteArray())
                .get(0).get("id").asText();
        mockMvc.perform(get("/api/v1/admin/verification-requests/{requestId}/evidence", verificationId)
                        .session(admin))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/admin/verification-requests/{requestId}/decision", verificationId)
                        .session(admin)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"VERIFIED","reason":"Synthetic demo walkthrough only"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"));
        mockMvc.perform(get("/api/v1/admin/users").session(admin))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/reports").session(admin))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/auth/otp-challenges")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNumber":"+15550100199","purpose":"WORKER_REGISTRATION"}
                                """))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/identity-verifications")
                        .session(worker)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"purpose":"Real identity submission is disabled in this demo","consent":true}
                                """))
                .andExpect(status().isForbidden());

        MockMultipartFile identityDocument = new MockMultipartFile(
                "file",
                "do-not-collect.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "synthetic-only".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/v1/identity-verifications/00000000-0000-0000-0000-000000000000/evidence")
                        .file(identityDocument)
                        .session(worker)
                        .with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/worker/profile/photo")
                        .session(worker)
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void visitorsCanCreateSyntheticWorkerAndEmployerAccountsWithoutPhoneVerification() throws Exception {
        MvcResult createdWorker = mockMvc.perform(post("/api/v1/demo/accounts")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"WORKER","password":"WorkerCreated#2027"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("WORKER"))
                .andReturn();
        String workerLoginId = jsonMapper.readTree(createdWorker.getResponse().getContentAsByteArray())
                .get("loginId").asText();
        assertTrue(workerLoginId.matches("\\+120255501\\d{2}"));
        MockHttpSession createdWorkerSession = login(workerLoginId, "WorkerCreated#2027", "WORKER");
        mockMvc.perform(get("/api/v1/worker/profile").session(createdWorkerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value(containsString("Demo Worker")));

        MvcResult createdEmployer = mockMvc.perform(post("/api/v1/demo/accounts")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"EMPLOYER","password":"EmployerCreated#2027"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("EMPLOYER"))
                .andReturn();
        String employerLoginId = jsonMapper.readTree(createdEmployer.getResponse().getContentAsByteArray())
                .get("loginId").asText();
        assertTrue(employerLoginId.matches("\\+120255501\\d{2}"));
        MockHttpSession createdEmployerSession = login(employerLoginId, "EmployerCreated#2027", "EMPLOYER");
        mockMvc.perform(get("/api/v1/employer/profile").session(createdEmployerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value(containsString("Demo Household")));
        mockMvc.perform(get("/api/v1/worker/profile").session(createdWorkerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNumber").value(workerLoginId));
        mockMvc.perform(get("/api/v1/employer/profile").session(createdWorkerSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/worker/profile").session(createdEmployerSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/demo/accounts")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"ADMIN","password":"NotAnAdmin#2027"}
                                """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/auth/worker-registrations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNumber":"+15550100999","password":"NotRegistered#2027"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    private MockHttpSession login(String phone, String password, String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/sessions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phoneNumber":"%s","password":"%s","role":"%s"}
                                """.formatted(phone, password, role)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
