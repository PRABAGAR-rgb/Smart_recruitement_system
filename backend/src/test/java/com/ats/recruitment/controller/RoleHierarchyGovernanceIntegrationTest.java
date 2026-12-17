package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobModerationStatus;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Resume;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.entity.WorkMode;
import com.ats.recruitment.repository.ApplicationNoteRepository;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.AuditLogRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.HiringDecisionRepository;
import com.ats.recruitment.repository.InterviewFeedbackRepository;
import com.ats.recruitment.repository.InterviewHistoryRepository;
import com.ats.recruitment.repository.InterviewRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.OfferHistoryRepository;
import com.ats.recruitment.repository.OfferRepository;
import com.ats.recruitment.repository.OnboardingHandoffRepository;
import com.ats.recruitment.repository.OnboardingTaskRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.RecruitmentSettingRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_phase9_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/phase9-resumes"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoleHierarchyGovernanceIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyAdminRepository companyAdminRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private ResumeRepository resumeRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private ApplicationStatusHistoryRepository applicationHistoryRepository;
    @Autowired private ApplicationNoteRepository applicationNoteRepository;
    @Autowired private InterviewRepository interviewRepository;
    @Autowired private InterviewHistoryRepository interviewHistoryRepository;
    @Autowired private InterviewFeedbackRepository feedbackRepository;
    @Autowired private HiringDecisionRepository hiringDecisionRepository;
    @Autowired private OfferRepository offerRepository;
    @Autowired private OfferHistoryRepository offerHistoryRepository;
    @Autowired private OnboardingHandoffRepository onboardingHandoffRepository;
    @Autowired private OnboardingTaskRepository onboardingTaskRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private RecruitmentSettingRepository settingRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User superAdmin;
    private User companyAdminAUser;
    private User recruiterA1User;
    private User recruiterA2User;
    private User recruiterBUser;
    private User candidateUser;

    private Company companyA;
    private Company companyB;
    private Recruiter recruiterA1;
    private Recruiter recruiterA2;
    private Recruiter recruiterB;
    private Candidate candidate;
    private Resume candidateResume;
    private Job jobA1;
    private Job jobA2;
    private Job jobB;
    private Application appA2;
    private Application appB;

    private String superAdminToken;
    private String companyAdminAToken;
    private String recruiterA1Token;
    private String candidateToken;

    @BeforeEach
    void setUp() throws Exception {
        auditLogRepository.deleteAll();
        settingRepository.deleteAll();
        onboardingTaskRepository.deleteAll();
        onboardingHandoffRepository.deleteAll();
        offerHistoryRepository.deleteAll();
        offerRepository.deleteAll();
        hiringDecisionRepository.deleteAll();
        feedbackRepository.deleteAll();
        interviewHistoryRepository.deleteAll();
        interviewRepository.deleteAll();
        notificationRepository.deleteAll();
        applicationNoteRepository.deleteAll();
        applicationHistoryRepository.deleteAll();
        applicationRepository.deleteAll();
        jobRepository.deleteAll();
        resumeRepository.deleteAll();
        companyAdminRepository.deleteAll();
        recruiterRepository.deleteAll();
        candidateRepository.deleteAll();
        companyRepository.deleteAll();
        userRepository.deleteAll();

        companyA = createCompany("Alpha Systems", CompanyApprovalStatus.APPROVED, true);
        companyB = createCompany("Beta Holdings", CompanyApprovalStatus.APPROVED, true);

        superAdmin = createUser("Super Admin", "superadmin@test.local", Role.SUPER_ADMIN);
        companyAdminAUser = createUser("Company Admin A", "ca-alpha@test.local", Role.COMPANY_ADMIN);
        recruiterA1User = createUser("Recruiter A1", "rec-a1@test.local", Role.RECRUITER);
        recruiterA2User = createUser("Recruiter A2", "rec-a2@test.local", Role.RECRUITER);
        recruiterBUser = createUser("Recruiter B", "rec-b@test.local", Role.RECRUITER);
        candidateUser = createUser("Candidate Jane", "jane@test.local", Role.CANDIDATE);

        CompanyAdmin caLink = new CompanyAdmin();
        caLink.setUser(companyAdminAUser);
        caLink.setCompany(companyA);
        companyAdminRepository.save(caLink);

        recruiterA1 = createRecruiter(recruiterA1User, companyA, "Tech Recruiter");
        recruiterA2 = createRecruiter(recruiterA2User, companyA, "Senior Recruiter");
        recruiterB = createRecruiter(recruiterBUser, companyB, "HR Lead");

        candidate = new Candidate();
        candidate.setUser(candidateUser);
        candidate.setHeadline("Backend Engineer");
        candidate = candidateRepository.save(candidate);

        Path resumePath = Path.of("target/test-uploads/phase9-resumes/jane-test.pdf");
        Files.createDirectories(resumePath.getParent());
        Files.write(resumePath, "%PDF-1.4\n%Test".getBytes(StandardCharsets.US_ASCII));

        candidateResume = new Resume();
        candidateResume.setCandidate(candidate);
        candidateResume.setFileName("jane-test.pdf");
        candidateResume.setStoredFilePath(resumePath.toAbsolutePath().toString());
        candidateResume.setContentType("application/pdf");
        candidateResume.setFileSize(14L);
        candidateResume.setPrimary(true);
        candidateResume = resumeRepository.save(candidateResume);

        jobA1 = createJob("Alpha Platform Engineer", companyA, recruiterA1, JobStatus.OPEN);
        jobA2 = createJob("Alpha Data Scientist", companyA, recruiterA2, JobStatus.OPEN);
        jobB = createJob("Beta Product Manager", companyB, recruiterB, JobStatus.OPEN);

        appA2 = createApplication(jobA2, candidate, candidateResume);
        appB = createApplication(jobB, candidate, candidateResume);

        superAdminToken = jwtService.generateToken(superAdmin);
        companyAdminAToken = jwtService.generateToken(companyAdminAUser);
        recruiterA1Token = jwtService.generateToken(recruiterA1User);
        candidateToken = jwtService.generateToken(candidateUser);
    }

    @Test
    void publicRegistrationRejectsPrivilegedRolesAndCompanyProposalIsPendingOnly() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Fake Super Admin",
                                  "email": "fake-sa@test.local",
                                  "password": "Password123!",
                                  "role": "SUPER_ADMIN"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Fake Company Admin",
                                  "email": "fake-ca@test.local",
                                  "password": "Password123!",
                                  "role": "COMPANY_ADMIN"
                                }
                                """))
                .andExpect(status().isForbidden());

        long usersBefore = userRepository.count();

        MvcResult proposalRes = mockMvc.perform(post("/api/v1/company-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Gamma Labs",
                                  "industry": "AI Research",
                                  "location": "Hyderabad",
                                  "contactEmail": "hello@gammalabs.example"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.approvalStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.active").value(false))
                .andReturn();

        JsonNode created = objectMapper.readTree(proposalRes.getResponse().getContentAsString()).path("data");
        Company saved = companyRepository.findById(created.path("id").asLong()).orElseThrow();
        assertEquals(CompanyApprovalStatus.PENDING, saved.getApprovalStatus());
        assertFalse(saved.isActive());
        assertEquals(usersBefore, userRepository.count());
    }

    @Test
    void strictRoleIsolationAndTenantBoundariesBlockUnauthorizedCalls() throws Exception {
        // CANDIDATE cannot access staff, company admin, or super admin endpoints
        mockMvc.perform(get("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/company-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/super-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        // RECRUITER cannot access Company Admin or Super Admin routes
        mockMvc.perform(get("/api/v1/company-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterA1Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/super-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterA1Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/users/search")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterA1Token))
                .andExpect(status().isForbidden());

        // RECRUITER A1 cannot access colleague A2's unassigned job, applications, or private resume (since A1 has no application on resume)
        mockMvc.perform(get("/api/v1/manage/jobs/" + jobA2.getId() + "/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterA1Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/manage/applications/" + appA2.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterA1Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/resumes/" + candidateResume.getId() + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterA1Token))
                .andExpect(status().isForbidden());

        // COMPANY_ADMIN A cannot access Super Admin routes, candidate routes, or Company B resources
        mockMvc.perform(get("/api/v1/super-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/manage/jobs/" + jobB.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/manage/applications/" + appB.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken))
                .andExpect(status().isForbidden());
        // Company Admin A can download candidateResume because candidate applied to Company A (appA2)
        mockMvc.perform(get("/api/v1/resumes/" + candidateResume.getId() + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken))
                .andExpect(status().isOk());
        // Company Admin A cannot assign Company B's recruiter to Company A's job
        mockMvc.perform(patch("/api/v1/company-admin/jobs/" + jobA1.getId() + "/assign-recruiter")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recruiterId\":" + recruiterB.getId() + "}"))
                .andExpect(status().isForbidden());
        // Company Admin A can manage colleague A2's job inside Company A
        mockMvc.perform(get("/api/v1/manage/jobs/" + jobA2.getId() + "/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken))
                .andExpect(status().isOk());

        // SUPER_ADMIN cannot call Company-Admin-only or Candidate-only endpoints
        mockMvc.perform(get("/api/v1/company-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void superAdminAndCompanyAdminLifecycleModerationAndLastAdminProtection() throws Exception {
        // 1. Candidate reports Job A1 -> FLAGGED; Super Admin hides Job A1 -> invisible to public & apply blocked
        mockMvc.perform(post("/api/v1/jobs/" + jobA1.getId() + "/report")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Contains misleading compensation figures\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/super-admin/jobs/" + jobA1.getId() + "/moderate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moderationStatus\":\"HIDDEN_BY_ADMIN\",\"note\":\"Policy violation\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.moderationStatus").value("HIDDEN_BY_ADMIN"));

        mockMvc.perform(get("/api/v1/jobs/" + jobA1.getId()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobId\":" + jobA1.getId() + "}"))
                .andExpect(status().isBadRequest());

        // Restore job & suspend Company A -> jobs disappear from public listing & applications blocked
        mockMvc.perform(patch("/api/v1/super-admin/jobs/" + jobA1.getId() + "/moderate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moderationStatus\":\"CLEAR\",\"note\":\"Resolved\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/super-admin/companies/" + companyA.getId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false,\"note\":\"Suspended for verification\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(get("/api/v1/jobs/" + jobA1.getId()))
                .andExpect(status().isNotFound());

        // Reactivate Company A
        mockMvc.perform(patch("/api/v1/super-admin/companies/" + companyA.getId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true,\"note\":\"Verified\"}"))
                .andExpect(status().isOk());

        // 2. Company Admin updates own company, invites recruiter, and reassigns job A1
        mockMvc.perform(put("/api/v1/company-admin/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Alpha Systems Updated",
                                  "industry": "Cloud Infrastructure",
                                  "location": "Bengaluru",
                                  "contactEmail": "talent@alpha.example"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Alpha Systems Updated"));

        MvcResult inviteRes = mockMvc.perform(post("/api/v1/company-admin/recruiters")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "New Alpha Recruiter",
                                  "email": "new-rec@alpha.test.local",
                                  "password": "Password123!",
                                  "jobTitle": "Talent Partner",
                                  "department": "Engineering"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long newRecruiterId = objectMapper.readTree(inviteRes.getResponse().getContentAsString())
                .path("data").path("recruiterId").asLong();

        mockMvc.perform(patch("/api/v1/company-admin/jobs/" + jobA1.getId() + "/assign-recruiter")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recruiterId\":" + newRecruiterId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recruiterName").value("New Alpha Recruiter"));

        // 3. Last active Super Admin protection
        mockMvc.perform(patch("/api/v1/admin/users/" + superAdmin.getId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/admin/users/" + superAdmin.getId() + "/role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CANDIDATE\"}"))
                .andExpect(status().isBadRequest());

        assertTrue(auditLogRepository.count() > 0);
    }

    private Company createCompany(String name, CompanyApprovalStatus approvalStatus, boolean active) {
        Company company = new Company();
        company.setName(name);
        company.setIndustry("Software");
        company.setLocation("Bengaluru");
        company.setApprovalStatus(approvalStatus);
        company.setActive(active);
        return companyRepository.save(company);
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

    private Recruiter createRecruiter(User user, Company company, String title) {
        Recruiter recruiter = new Recruiter();
        recruiter.setUser(user);
        recruiter.setCompany(company);
        recruiter.setJobTitle(title);
        recruiter.setDepartment("Talent");
        return recruiterRepository.save(recruiter);
    }

    private Job createJob(String title, Company company, Recruiter recruiter, JobStatus status) {
        Job job = new Job();
        job.setCompany(company);
        job.setRecruiter(recruiter);
        job.setTitle(title);
        job.setDescription("Build scalable cloud recruitment services.");
        job.setDepartment("Engineering");
        job.setLocation("Bengaluru");
        job.setEmploymentType(EmploymentType.FULL_TIME);
        job.setWorkMode(WorkMode.HYBRID);
        job.setMinExperience(2);
        job.setStatus(status);
        job.setModerationStatus(JobModerationStatus.CLEAR);
        return jobRepository.save(job);
    }

    private Application createApplication(Job job, Candidate candidate, Resume resume) {
        Application app = new Application();
        app.setJob(job);
        app.setCandidate(candidate);
        app.setResume(resume);
        app.setStatus("APPLIED");
        return applicationRepository.save(app);
    }
}
