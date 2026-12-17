package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.AuditLogRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.ResumeRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_company_admin_job_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/company-admin-jobs"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompanyAdminJobManagementIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyAdminRepository companyAdminRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private ResumeRepository resumeRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private ApplicationStatusHistoryRepository applicationHistoryRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private String companyAAdminToken;
    private String companyBAdminToken;
    private String recruiterToken;
    private String interviewerToken;
    private String candidateToken;
    private String superAdminToken;
    private Long companyARecruiterId;
    private Long companyAInterviewerUserId;

    @BeforeEach
    void setUp() throws Exception {
        auditLogRepository.deleteAll();
        notificationRepository.deleteAll();
        applicationHistoryRepository.deleteAll();
        applicationRepository.deleteAll();
        resumeRepository.deleteAll();
        jobRepository.deleteAll();
        candidateRepository.deleteAll();
        companyAdminRepository.deleteAll();
        recruiterRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        User superAdmin = createUser("Super Admin", "superadmin.job@test.local", Role.SUPER_ADMIN);
        superAdminToken = jwtService.generateToken(superAdmin);

        Company companyA = new Company();
        companyA.setName("Aurora Tech");
        companyA.setIndustry("Cloud Software");
        companyA.setLocation("Bengaluru, India");
        companyA.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyA.setActive(true);
        companyA = companyRepository.save(companyA);

        Company companyB = new Company();
        companyB.setName("Boreal Systems");
        companyB.setIndustry("FinTech");
        companyB.setLocation("Mumbai, India");
        companyB.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyB.setActive(true);
        companyB = companyRepository.save(companyB);

        User adminAUser = createUser("Asha Admin", "asha.admin@aurora.local", Role.COMPANY_ADMIN);
        CompanyAdmin caA = new CompanyAdmin();
        caA.setUser(adminAUser);
        caA.setCompany(companyA);
        caA.setJobTitle("Head of Talent");
        companyAdminRepository.save(caA);

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "asha.admin@aurora.local",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("COMPANY_ADMIN"))
                .andReturn();
        companyAAdminToken = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        User adminBUser = createUser("Vikram Other", "vikram.admin@boreal.local", Role.COMPANY_ADMIN);
        CompanyAdmin caB = new CompanyAdmin();
        caB.setUser(adminBUser);
        caB.setCompany(companyB);
        caB.setJobTitle("HR Director");
        companyAdminRepository.save(caB);
        companyBAdminToken = jwtService.generateToken(adminBUser);

        User recUser = createUser("Karan Recruiter", "karan.rec@aurora.local", Role.RECRUITER);
        Recruiter rec = new Recruiter();
        rec.setUser(recUser);
        rec.setCompany(companyA);
        rec.setJobTitle("Technical Recruiter");
        rec = recruiterRepository.save(rec);
        companyARecruiterId = rec.getId();
        recruiterToken = jwtService.generateToken(recUser);

        User intUser = createUser("Meera Interviewer", "meera.int@aurora.local", Role.INTERVIEWER);
        companyAInterviewerUserId = intUser.getId();
        interviewerToken = jwtService.generateToken(intUser);

        MvcResult candRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Neha Candidate",
                                  "email": "neha.cand@test.local",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        candidateToken = objectMapper.readTree(candRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    @Test
    void completeCompanyAdminJobWorkflowAndCandidateVisibility() throws Exception {
        String deadline = LocalDate.now().plusDays(30).toString();

        // 1. Company Admin creates a Draft job opening with all structured fields
        MvcResult createDraftRes = mockMvc.perform(post("/api/v1/company-admin/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Principal Java Platform Engineer",
                                  "department": "Platform Engineering",
                                  "jobCategory": "Software Architecture",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "HYBRID",
                                  "description": "Lead the architecture and scalability of core recruitment cloud services.",
                                  "responsibilities": "Design microservices, mentor senior engineers, drive reliability.",
                                  "requiredSkills": ["Java", "Spring Boot", "MySQL"],
                                  "preferredSkills": ["Kubernetes", "Redis"],
                                  "educationalQualification": "B.Tech in Computer Science or equivalent",
                                  "experienceLevel": "Senior (5+ yrs)",
                                  "minExperience": 6,
                                  "maxExperience": 10,
                                  "minSalary": 1800000,
                                  "maxSalary": 2600000,
                                  "salaryPeriod": "ANNUAL",
                                  "currency": "INR",
                                  "salaryNegotiable": true,
                                  "country": "India",
                                  "state": "Karnataka",
                                  "city": "Bengaluru",
                                  "officeLocation": "Outer Ring Road Tech Hub",
                                  "vacancies": 2,
                                  "applicationDeadline": "%s",
                                  "hiringManager": "Siddharth Rao",
                                  "assignedRecruiterIds": [%d],
                                  "assignedInterviewerIds": [%d],
                                  "interviewRounds": "1. Coding\\n2. Architecture\\n3. Bar Raiser",
                                  "screeningCriteria": "6+ years Spring Boot and MySQL optimization",
                                  "publishImmediately": false
                                }
                                """.formatted(deadline, companyARecruiterId, companyAInterviewerUserId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.company.name").value("Aurora Tech"))
                .andExpect(jsonPath("$.data.location").value("Bengaluru, Karnataka, India"))
                .andExpect(jsonPath("$.data.currency").value("INR"))
                .andExpect(jsonPath("$.data.salaryPeriod").value("ANNUAL"))
                .andExpect(jsonPath("$.data.vacancies").value(2))
                .andExpect(jsonPath("$.data.requiredSkills", hasSize(3)))
                .andExpect(jsonPath("$.data.preferredSkills", hasSize(2)))
                .andReturn();

        long jobId = objectMapper.readTree(createDraftRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 2. Dashboard reflects Draft = 1, Published = 0
        mockMvc.perform(get("/api/v1/company-admin/jobs/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalJobs").value(1))
                .andExpect(jsonPath("$.data.draftJobs").value(1))
                .andExpect(jsonPath("$.data.publishedJobs").value(0));

        // 3. Draft job is NOT visible on Candidate Job Search
        mockMvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", not(hasItem((int) jobId))));

        mockMvc.perform(get("/api/v1/jobs/" + jobId))
                .andExpect(status().isNotFound());

        // 4. Preview & Edit Draft
        mockMvc.perform(get("/api/v1/company-admin/jobs/" + jobId + "/preview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Principal Java Platform Engineer"));

        mockMvc.perform(put("/api/v1/company-admin/jobs/" + jobId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Staff Java Platform Engineer",
                                  "department": "Platform Engineering",
                                  "jobCategory": "Software Architecture",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "HYBRID",
                                  "description": "Lead the architecture and scalability of core recruitment cloud services across regions.",
                                  "responsibilities": "Design microservices, mentor senior engineers, drive reliability.",
                                  "requiredSkills": ["Java", "Spring Boot"],
                                  "preferredSkills": ["Kubernetes"],
                                  "educationalQualification": "B.Tech / M.Tech in CS",
                                  "experienceLevel": "Lead / Staff",
                                  "minExperience": 7,
                                  "maxExperience": 12,
                                  "minSalary": 2000000,
                                  "maxSalary": 3000000,
                                  "salaryPeriod": "ANNUAL",
                                  "currency": "INR",
                                  "salaryNegotiable": false,
                                  "country": "India",
                                  "state": "Karnataka",
                                  "city": "Bengaluru",
                                  "officeLocation": "Outer Ring Road Tech Hub",
                                  "vacancies": 3,
                                  "applicationDeadline": "%s",
                                  "hiringManager": "Siddharth Rao",
                                  "assignedRecruiterIds": [%d],
                                  "assignedInterviewerIds": [%d],
                                  "interviewRounds": "1. Coding\\n2. System Design\\n3. Final",
                                  "screeningCriteria": "Strong Java 25 and distributed architecture"
                                }
                                """.formatted(deadline, companyARecruiterId, companyAInterviewerUserId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Staff Java Platform Engineer"))
                .andExpect(jsonPath("$.data.vacancies").value(3));

        // 5. Publish Job -> OPEN, publishedAt set, visible on Candidate Job Search
        MvcResult publishRes = mockMvc.perform(patch("/api/v1/company-admin/jobs/" + jobId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andReturn();
        JsonNode publishedNode = objectMapper.readTree(publishRes.getResponse().getContentAsString()).path("data");
        assertFalse(publishedNode.path("publishedAt").isNull());

        mockMvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", hasItem((int) jobId)));

        // 6. Candidate Applies with PDF resume -> Application Count updates & Company Admin can view Applications
        mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(new MockMultipartFile(
                                "file",
                                "neha-resume.pdf",
                                "application/pdf",
                                "%PDF-1.4\n%Sample\n%%EOF".getBytes(java.nio.charset.StandardCharsets.US_ASCII)
                        ))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "jobId": %d
                                }
                                """.formatted(jobId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.jobTitle").value("Staff Java Platform Engineer"));

        mockMvc.perform(get("/api/v1/company-admin/jobs/" + jobId + "/applications-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applicationCount").value(1));

        mockMvc.perform(get("/api/v1/company-admin/jobs/" + jobId + "/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].candidate.fullName").value("Neha Candidate"));

        // 7. Pause -> Hidden from Candidate Search; Reopen -> Visible again; Close -> Hidden
        mockMvc.perform(patch("/api/v1/company-admin/jobs/" + jobId + "/pause")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAUSED"));

        mockMvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", not(hasItem((int) jobId))));

        mockMvc.perform(patch("/api/v1/company-admin/jobs/" + jobId + "/reopen")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        mockMvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", hasItem((int) jobId)));

        mockMvc.perform(patch("/api/v1/company-admin/jobs/" + jobId + "/close")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", not(hasItem((int) jobId))));

        // Cannot delete a non-draft job
        mockMvc.perform(delete("/api/v1/company-admin/jobs/" + jobId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tenantIsolationRoleGuardsAndDraftDelete() throws Exception {
        // Company A creates a draft without specifying recruiters (recruiter is null)
        MvcResult draftRes = mockMvc.perform(post("/api/v1/company-admin/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Remote Cloud Security Lead",
                                  "department": "Security",
                                  "employmentType": "CONTRACT",
                                  "workMode": "REMOTE",
                                  "description": "Own cloud security architecture and compliance audits.",
                                  "requiredSkills": ["AWS", "IAM"],
                                  "vacancies": 1,
                                  "publishImmediately": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.location").value("Remote"))
                .andExpect(jsonPath("$.data.recruiterName").value("Company Admin"))
                .andReturn();

        long draftId = objectMapper.readTree(draftRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Cross-company admin (Company B) MUST receive 403 on all access/mutation endpoints
        mockMvc.perform(get("/api/v1/company-admin/jobs/" + draftId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyBAdminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/company-admin/jobs/" + draftId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyBAdminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/company-admin/jobs/" + draftId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyBAdminToken))
                .andExpect(status().isForbidden());

        // Non-COMPANY_ADMIN roles MUST be denied from /api/v1/company-admin/jobs/**
        for (String token : new String[]{recruiterToken, interviewerToken, candidateToken, superAdminToken}) {
            mockMvc.perform(get("/api/v1/company-admin/jobs")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/v1/company-admin/jobs")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Unauthorized Job",
                                      "employmentType": "FULL_TIME",
                                      "workMode": "REMOTE",
                                      "description": "Should not be permitted for non company admin."
                                    }
                                    """))
                    .andExpect(status().isForbidden());
        }

        // Owning Company Admin deletes draft cleanly
        mockMvc.perform(delete("/api/v1/company-admin/jobs/" + draftId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAAdminToken))
                .andExpect(status().isOk());

        assertTrue(jobRepository.findById(draftId).isEmpty());
    }

    private User createUser(String fullName, String email, Role role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        user.setActive(true);
        return userRepository.save(user);
    }
}
