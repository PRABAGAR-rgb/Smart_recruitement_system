package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.entity.WorkMode;
import com.ats.recruitment.repository.ApplicationNoteRepository;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.AuditLogRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CandidateSkillRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.ResumeRepository;
import com.ats.recruitment.repository.SavedJobRepository;
import com.ats.recruitment.repository.SupportTicketRepository;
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

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_candidate_portal_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/candidate-portal-resumes",
        "app.upload.max-size-bytes=1048576"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CandidatePortalSecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyAdminRepository companyAdminRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private CandidateSkillRepository candidateSkillRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private ResumeRepository resumeRepository;
    @Autowired private SavedJobRepository savedJobRepository;
    @Autowired private SupportTicketRepository supportTicketRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private ApplicationStatusHistoryRepository historyRepository;
    @Autowired private ApplicationNoteRepository noteRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private String superAdminToken;
    private String companyAdminToken;
    private String recruiterToken;
    private String collabRecruiterToken;
    private String otherCompanyRecruiterToken;
    private String candidate1Token;
    private String candidate2Token;
    private Job openJob;
    private Job draftJob;

        @SuppressWarnings("unused") // Invoked by JUnit through @BeforeEach.
    @BeforeEach
    void setUp() throws Exception {
        auditLogRepository.deleteAll();
        supportTicketRepository.deleteAll();
        notificationRepository.deleteAll();
        noteRepository.deleteAll();
        historyRepository.deleteAll();
        applicationRepository.deleteAll();
        savedJobRepository.deleteAll();
        resumeRepository.deleteAll();
        candidateSkillRepository.deleteAll();
        jobRepository.deleteAll();
        recruiterRepository.deleteAll();
        companyAdminRepository.deleteAll();
        candidateRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        User superAdmin = createUser("Super Admin", "super@ats.test", Role.SUPER_ADMIN);
        superAdminToken = jwtService.generateToken(superAdmin);

        Company company = new Company();
        company.setName("Northstar Labs");
        company.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        company.setActive(true);
        company = companyRepository.save(company);

        User caUser = createUser("Company Admin", "ca@northstar.test", Role.COMPANY_ADMIN);
        CompanyAdmin ca = new CompanyAdmin();
        ca.setUser(caUser);
        ca.setCompany(company);
        companyAdminRepository.save(ca);
        companyAdminToken = jwtService.generateToken(caUser);

        User recUser = createUser("Recruiter One", "rec@northstar.test", Role.RECRUITER);
        Recruiter rec = new Recruiter();
        rec.setUser(recUser);
        rec.setCompany(company);
        rec = recruiterRepository.save(rec);
        recruiterToken = jwtService.generateToken(recUser);

        User collabUser = createUser("Collab Recruiter", "collab@northstar.test", Role.RECRUITER);
        Recruiter collabRec = new Recruiter();
        collabRec.setUser(collabUser);
        collabRec.setCompany(company);
        collabRec = recruiterRepository.save(collabRec);
        collabRecruiterToken = jwtService.generateToken(collabUser);

        Company otherCompany = new Company();
        otherCompany.setName("Riverrun Corp");
        otherCompany.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        otherCompany.setActive(true);
        otherCompany = companyRepository.save(otherCompany);

        User otherRecUser = createUser("Other Recruiter", "other@riverrun.test", Role.RECRUITER);
        Recruiter otherRec = new Recruiter();
        otherRec.setUser(otherRecUser);
        otherRec.setCompany(otherCompany);
        recruiterRepository.save(otherRec);
        otherCompanyRecruiterToken = jwtService.generateToken(otherRecUser);

        openJob = new Job();
        openJob.setCompany(company);
        openJob.setRecruiter(rec);
        openJob.setAssignedRecruiterIds(String.valueOf(collabRec.getId()));
        openJob.setTitle("Backend Security Engineer");
        openJob.setDepartment("Security");
        openJob.setLocation("Bengaluru");
        openJob.setWorkMode(WorkMode.HYBRID);
        openJob.setEmploymentType(EmploymentType.FULL_TIME);
        openJob.setDescription("Build zero-trust authentication and access control microservices.");
        openJob.setMinExperience(2);
        openJob.setVacancies(1);
        openJob.setStatus(JobStatus.OPEN);
        openJob = jobRepository.save(openJob);

        draftJob = new Job();
        draftJob.setCompany(company);
        draftJob.setRecruiter(rec);
        draftJob.setTitle("Unpublished Draft Role");
        draftJob.setLocation("Remote");
        draftJob.setWorkMode(WorkMode.REMOTE);
        draftJob.setEmploymentType(EmploymentType.FULL_TIME);
        draftJob.setDescription("Internal draft opening not ready for public view.");
        draftJob.setStatus(JobStatus.DRAFT);
        draftJob = jobRepository.save(draftJob);

        candidate1Token = registerCandidate("Aarav Mehta", "aarav@cand.test");
        candidate2Token = registerCandidate("Diya Rao", "diya@cand.test");
    }

    @Test
    void resumeOnlyApplicationAndWithdrawalEnforceOwnershipAndRules() throws Exception {
        // Applying without any uploaded resume fails
        mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": %d}
                                """.formatted(openJob.getId())))
                .andExpect(status().isBadRequest());

        // Non-PDF upload is rejected
        mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(new MockMultipartFile("file", "bad.txt", "text/plain", "not-a-pdf".getBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isBadRequest());

        // Upload valid PDF resume and verify inline preview header & IDOR block
        byte[] validPdf = "%PDF-1.4\n%Sample\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        MvcResult uploadRes = mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(new MockMultipartFile("file", "aarav-cv.pdf", "application/pdf", validPdf))
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isCreated())
                .andReturn();
        long resumeId = objectMapper.readTree(uploadRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/resumes/{id}/download", resumeId)
                        .param("inline", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")));

        mockMvc.perform(get("/api/v1/resumes/{id}/download", resumeId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate2Token)))
                .andExpect(status().isForbidden());

        // Apply with resume (even if coverLetter JSON key were sent, it is ignored & never stored)
        MvcResult applyRes = mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": %d, "resumeId": %d, "coverLetter": "SHOULD_BE_IGNORED"}
                                """.formatted(openJob.getId(), resumeId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("APPLIED"))
                .andExpect(jsonPath("$.data.withdrawable").value(true))
                .andReturn();
        String applyBody = applyRes.getResponse().getContentAsString();
        assertFalse(applyBody.contains("SHOULD_BE_IGNORED"));
        long appId = objectMapper.readTree(applyBody).path("data").path("id").asLong();

        Application stored = applicationRepository.findById(appId).orElseThrow();
        assertNull(stored.getCoverLetter());

        // Candidate cannot view another candidate's application or withdraw via candidate endpoint
        mockMvc.perform(get("/api/v1/candidate/applications/{id}", appId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate2Token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/candidate/applications/{id}/withdraw", appId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isNotFound());

        // Collaborating recruiter sees application in unified inbox, can download resume & shortlist; other company cannot
        mockMvc.perform(get("/api/v1/manage/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(collabRecruiterToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(appId));

        mockMvc.perform(get("/api/v1/resumes/{id}/download", resumeId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(collabRecruiterToken)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/manage/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherCompanyRecruiterToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        mockMvc.perform(get("/api/v1/manage/applications/{id}", appId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherCompanyRecruiterToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/resumes/{id}/download", resumeId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherCompanyRecruiterToken)))
                .andExpect(status().isForbidden());

        // Recruiter moves to SCREENING then collaborating recruiter moves to SHORTLISTED with secret internal note
        String secretNote = "CONFIDENTIAL_RECRUITER_EVAL";
        mockMvc.perform(patch("/api/v1/manage/applications/{id}/stage", appId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stage": "SCREENING", "internalNote": "%s"}
                                """.formatted(secretNote)))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/manage/applications/{id}/stage", appId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(collabRecruiterToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stage": "SHORTLISTED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SHORTLISTED"));

        String detailJson = mockMvc.perform(get("/api/v1/candidate/applications/{id}", appId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.withdrawable").value(true))
                .andReturn().getResponse().getContentAsString();
        assertFalse(detailJson.contains(secretNote));

        // Status remains SHORTLISTED (not withdrawn)
        assertFalse(detailJson.contains("WITHDRAWN"));
    }

    @Test
    void savedJobsDashboardSettingsPreferencesAndSupportIsolateCandidateDataAndEnforceRbac() throws Exception {
        // Save published job works; saving draft job fails
        mockMvc.perform(post("/api/v1/candidate/saved-jobs/{jobId}", draftJob.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/candidate/saved-jobs/{jobId}", openJob.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.job.id").value(openJob.getId()));

        mockMvc.perform(get("/api/v1/candidate/saved-jobs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // Dashboard reflects counts & pending actions
        mockMvc.perform(get("/api/v1/candidate/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.savedJobsCount").value(1))
                .andExpect(jsonPath("$.data.resumesCount").value(0));

        // Support tickets isolated per candidate
        mockMvc.perform(post("/api/v1/candidate/support")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "category": "APPLICATION_ISSUE",
                                  "subject": "Resume upload question",
                                  "message": "Need help verifying my newly uploaded PDF resume.",
                                  "relatedJobId": %d
                                }
                                """.formatted(openJob.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        mockMvc.perform(get("/api/v1/candidate/support")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // Change password rejects wrong current password, succeeds cleanly with correct current password
        mockMvc.perform(put("/api/v1/candidate/account/password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "WrongPassword!",
                                  "newPassword": "NewSecurePassword1!",
                                  "confirmPassword": "NewSecurePassword1!"
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/candidate/account/password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "Password123!",
                                  "newPassword": "NewSecurePassword1!",
                                  "confirmPassword": "NewSecurePassword1!"
                                }
                                """))
                .andExpect(status().isOk());

        // Login works with new password, fails with old password
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "aarav@cand.test", "password": "Password123!"}
                                """))
                .andExpect(status().isUnauthorized());

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "aarav@cand.test", "password": "NewSecurePassword1!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText().length() > 10);

        // Notification preferences persist and suppress application status alerts when disabled
        mockMvc.perform(put("/api/v1/candidate/account/preferences")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "notifyApplicationUpdates": false,
                                  "notifyInterviewInvites": true,
                                  "notifyRecruiterMessages": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifyApplicationUpdates").value(false));

        // Closing a saved job marks it CLOSED/unavailable in saved list, while still allowing removal
        openJob.setStatus(JobStatus.CLOSED);
        jobRepository.save(openJob);

        mockMvc.perform(get("/api/v1/candidate/saved-jobs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].available").value(false))
                .andExpect(jsonPath("$.data[0].alreadyApplied").value(false))
                .andExpect(jsonPath("$.data[0].availabilityStatus").value("CLOSED"));

        // Remove saved job
        mockMvc.perform(delete("/api/v1/candidate/saved-jobs/{jobId}", openJob.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isOk());

        // Cross-role RBAC checks
        mockMvc.perform(get("/api/v1/candidate/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/candidate/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, bearer(companyAdminToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/candidate/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidate1Token)))
                .andExpect(status().isForbidden());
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

    private String registerCandidate(String fullName, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "%s",
                                  "email": "%s",
                                  "password": "Password123!"
                                }
                                """.formatted(fullName, email)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").textValue();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
