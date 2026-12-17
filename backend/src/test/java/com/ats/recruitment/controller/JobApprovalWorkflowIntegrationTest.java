package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JobApprovalWorkflowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyAdminRepository companyAdminRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User recruiterA;
    private User adminA;
    private User adminB;

    @BeforeEach
    public void setUp() {
        String suffix = String.valueOf(System.nanoTime());

        Company companyA = new Company();
        companyA.setName("Approval Acme " + suffix);
        companyA.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyA.setActive(true);
        companyA = companyRepository.save(companyA);

        Company companyB = new Company();
        companyB.setName("Approval Beta " + suffix);
        companyB.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyB.setActive(true);
        companyB = companyRepository.save(companyB);

        recruiterA = createUser("Recruiter A", "recruiter.approval." + suffix + "@acme.test", Role.RECRUITER);
        Recruiter r = new Recruiter();
        r.setUser(recruiterA);
        r.setCompany(companyA);
        recruiterRepository.save(r);

        adminA = createUser("Admin A", "admina.approval." + suffix + "@acme.test", Role.COMPANY_ADMIN);
        CompanyAdmin caA = new CompanyAdmin();
        caA.setUser(adminA);
        caA.setCompany(companyA);
        companyAdminRepository.save(caA);

        adminB = createUser("Admin B", "adminb.approval." + suffix + "@beta.test", Role.COMPANY_ADMIN);
        CompanyAdmin caB = new CompanyAdmin();
        caB.setUser(adminB);
        caB.setCompany(companyB);
        companyAdminRepository.save(caB);
    }

    @Test
    void fullJobApprovalWorkflowEnforcesRbacAndTracksHistory() throws Exception {
        String recruiterToken = jwtService.generateToken(recruiterA);
        String adminAToken = jwtService.generateToken(adminA);
        String adminBToken = jwtService.generateToken(adminB);

        String uniqueTitle = "Backend Approval Engineer " + System.nanoTime();
        String payload = """
                {
                  "title": "%s",
                  "description": "Design and maintain scalable recruitment APIs and review pipelines.",
                  "location": "Bengaluru, India",
                  "employmentType": "FULL_TIME",
                  "workMode": "HYBRID",
                  "minExperience": 2,
                  "maxExperience": 5,
                  "vacancies": 2,
                  "requiredSkills": ["Java", "Spring Boot"],
                  "requiredDocuments": ["Resume (PDF)"],
                  "screeningQuestions": ["Do you have Java experience?"],
                  "submitForApproval": true
                }
                """.formatted(uniqueTitle);

        // 1. Recruiter submits job for approval -> PENDING_APPROVAL
        MvcResult createRes = mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.data.approvalHistory[0].action").value("SUBMITTED_FOR_APPROVAL"))
                .andReturn();

        String jobId = new tools.jackson.databind.ObjectMapper()
                .readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asString();

        // 2. Pending job is NOT visible on public candidate jobs endpoint
        mockMvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", not(hasItem(uniqueTitle))));

        // 3. Duplicate submission is rejected
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/submit-approval")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isBadRequest());

        // 4. Recruiter cannot self-approve/publish
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/company-admin/jobs/" + jobId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());

        // 5. Cross-company admin B cannot approve company A's job
        mockMvc.perform(post("/api/v1/company-admin/jobs/" + jobId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminBToken))
                .andExpect(status().isNotFound());

        // 6. Company Admin A sees it in pending queue
        mockMvc.perform(get("/api/v1/company-admin/jobs/pending-approval")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", hasItem(uniqueTitle)));

        // 7. Requesting changes requires a comment
        mockMvc.perform(post("/api/v1/company-admin/jobs/" + jobId + "/request-changes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"\"}"))
                .andExpect(status().isBadRequest());

        // 8. Company Admin A requests changes with comment -> CHANGES_REQUESTED
        mockMvc.perform(post("/api/v1/company-admin/jobs/" + jobId + "/request-changes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Please clarify hybrid days per week.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CHANGES_REQUESTED"))
                .andExpect(jsonPath("$.data.reviewComments").value("Please clarify hybrid days per week."));

        // 9. Recruiter resubmits -> PENDING_APPROVAL
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/submit-approval")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"));

        // 10. Company Admin A approves & publishes -> OPEN and visible to candidates
        mockMvc.perform(post("/api/v1/company-admin/jobs/" + jobId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Approved for hiring.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.approvalHistory[*].action", hasItem("APPROVED_AND_PUBLISHED")));

        mockMvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", hasItem(uniqueTitle)));
    }

    private User createUser(String name, String email, Role role) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Password123!"));
        u.setRole(role);
        u.setActive(true);
        return userRepository.save(u);
    }
}
