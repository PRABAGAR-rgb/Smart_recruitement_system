package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Interview;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.InterviewType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.OfferStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.entity.WorkMode;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.repository.ApplicationNoteRepository;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.AuditLogRepository;
import com.ats.recruitment.repository.CandidateRepository;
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
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
import com.ats.recruitment.service.AdminUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_phase7_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/phase7-resumes"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAuditSettingsAndReportsIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AdminUserService adminUserService;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private CandidateRepository candidateRepository;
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

    private User admin1;
    private User admin2;
    private User recruiterAUser;
    private User recruiterBUser;
    private User interviewerUser;
    private User candidateUser;
    private Company companyA;
    private Company companyB;
    private Job jobA;
    private Job jobB;
    private Application appA1;

    private String admin1Token;
    private String recruiterAToken;
    private String interviewerToken;
    private String candidateToken;

    @BeforeEach
    void setUp() {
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
        recruiterRepository.deleteAll();
        candidateRepository.deleteAll();
        companyRepository.deleteAll();
        userRepository.deleteAll();

        companyA = saveCompany("Alpha Corp");
        companyB = saveCompany("Beta Labs");

        admin1 = saveUser("Primary Admin", "admin1@ats.test", Role.ADMIN);
        admin2 = saveUser("Secondary Admin", "admin2@ats.test", Role.ADMIN);
        recruiterAUser = saveUser("Recruiter Alpha", "recruiter.a@ats.test", Role.RECRUITER);
        recruiterBUser = saveUser("Recruiter Beta", "recruiter.b@ats.test", Role.RECRUITER);
        interviewerUser = saveUser("Panel Interviewer", "panel@ats.test", Role.INTERVIEWER);
        candidateUser = saveUser("Jane Applicant", "jane@ats.test", Role.CANDIDATE);

        Recruiter recA = saveRecruiter(recruiterAUser, companyA);
        Recruiter recB = saveRecruiter(recruiterBUser, companyB);
        var cand = saveCandidate(candidateUser);

        jobA = createJob(recA, companyA, "Platform Java Engineer", JobStatus.OPEN);
        jobB = createJob(recB, companyB, "Product Designer", JobStatus.OPEN);

        appA1 = createApplication(jobA, cand, "SCREENING", LocalDateTime.now().minusDays(6));
        createApplication(jobB, cand, "APPLIED", LocalDateTime.now().minusDays(2));

        admin1Token = jwtService.generateToken(admin1);
        recruiterAToken = jwtService.generateToken(recruiterAUser);
        interviewerToken = jwtService.generateToken(interviewerUser);
        candidateToken = jwtService.generateToken(candidateUser);
    }

    @Test
    void adminEndpointsRejectNonAdminAndPublicRegistrationBlocksPrivilegedRoles() throws Exception {
        for (String token : new String[]{recruiterAToken, interviewerToken, candidateToken}) {
            mockMvc.perform(get("/api/v1/admin/users/search")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/admin/settings")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/admin/audit-logs")
                            .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isForbidden());
        }

        // Public registration cannot grant ADMIN or RECRUITER
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Self Admin",
                                  "email": "attacker@ats.test",
                                  "password": "Password123!",
                                  "role": "ADMIN"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void userManagementSupportsSearchRoleChangeLastAdminGuardAndAudit() throws Exception {
        // Search & detail view
        mockMvc.perform(get("/api/v1/admin/users/search")
                        .param("role", "INTERVIEWER")
                        .param("q", "panel")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].email").value("panel@ats.test"));

        mockMvc.perform(get("/api/v1/admin/users/{id}", recruiterAUser.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyName").value("Alpha Corp"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());

        // Change role of interviewer -> RECRUITER and verify audit entry
        mockMvc.perform(patch("/api/v1/admin/users/{id}/role", interviewerUser.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role": "RECRUITER",
                                  "companyId": %d,
                                  "jobTitle": "Talent Partner"
                                }
                                """.formatted(companyA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("RECRUITER"));

        // Demote secondary admin -> INTERVIEWER works while admin1 remains active
        mockMvc.perform(patch("/api/v1/admin/users/{id}/role", admin2.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role": "INTERVIEWER"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("INTERVIEWER"));

        // Now admin1 is the LAST active admin: self-deactivation & external last-admin deactivation/demotion both fail
        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", admin1.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"active": false}
                                """))
                .andExpect(status().isBadRequest());

        assertThrows(BadRequestException.class,
                () -> adminUserService.updateUserStatus(admin1.getId(), 999999L, false));
        assertThrows(BadRequestException.class,
                () -> adminUserService.updateUserRole(
                        admin1.getId(),
                        999999L,
                        new com.ats.recruitment.dto.request.UpdateUserRoleRequest(Role.RECRUITER, companyA.getId(), null, null, null)
                ));

        // Audit logs contain USER_ROLE_CHANGED and never expose password/hash
        String auditJson = mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .param("entityType", "USER")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andReturn().getResponse().getContentAsString();
        assertTrue(auditJson.contains("USER_ROLE_CHANGED"));
        assertFalse(auditJson.contains("Password123!"));
    }

    @Test
    void configurableSettingsProtectActiveDataAndRecordAuditLogs() throws Exception {
        // Active scheduled interview uses ONLINE
        Interview activeInterview = new Interview();
        activeInterview.setApplication(appA1);
        activeInterview.setScheduledByUser(recruiterAUser);
        activeInterview.setTitle("Architecture Round");
        activeInterview.setInterviewType(InterviewType.ONLINE);
        activeInterview.setScheduledAt(LocalDateTime.now().plusDays(2));
        activeInterview.setTimeZone("UTC");
        activeInterview.setDurationMinutes(45);
        activeInterview.setStatus(InterviewStatus.SCHEDULED);
        interviewRepository.save(activeInterview);

        // Removing SCREENING (in use by appA1) -> 400
        mockMvc.perform(put("/api/v1/admin/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pipelineStages": ["APPLIED", "INTERVIEW", "OFFER", "HIRED", "REJECTED"],
                                  "enabledInterviewTypes": ["ONLINE", "ONSITE", "PHONE"],
                                  "onboardingTaskTemplates": [
                                    {"title":"Welcome","description":"Intro","ownerLabel":"Recruiter","dueOffsetDays":2,"candidateVisible":true}
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Disabling ONLINE (in use by activeInterview) -> 400
        mockMvc.perform(put("/api/v1/admin/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pipelineStages": ["APPLIED", "SCREENING", "INTERVIEW", "OFFER", "HIRED", "REJECTED"],
                                  "enabledInterviewTypes": ["ONSITE"],
                                  "onboardingTaskTemplates": [
                                    {"title":"Welcome","description":"Intro","ownerLabel":"Recruiter","dueOffsetDays":2,"candidateVisible":true}
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Sensitive onboarding keyword ("SSN") -> 400
        mockMvc.perform(put("/api/v1/admin/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pipelineStages": ["APPLIED", "SCREENING", "INTERVIEW", "OFFER", "HIRED", "REJECTED"],
                                  "enabledInterviewTypes": ["ONLINE", "ONSITE"],
                                  "onboardingTaskTemplates": [
                                    {"title":"Collect SSN form","description":"Tax check","ownerLabel":"Admin","dueOffsetDays":2,"candidateVisible":false}
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Valid update adding TECHNICAL_REVIEW, disabling unused PHONE, and custom template -> 200 + audit
        mockMvc.perform(put("/api/v1/admin/settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pipelineStages": ["APPLIED", "SCREENING", "TECHNICAL_REVIEW", "INTERVIEW", "OFFER", "HIRED", "REJECTED"],
                                  "enabledInterviewTypes": ["ONLINE", "ONSITE"],
                                  "onboardingTaskTemplates": [
                                    {"title":"Team Kickoff","description":"Meet your mentor","ownerLabel":"Recruiter","dueOffsetDays":3,"candidateVisible":true}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pipelineStages[2]").value("TECHNICAL_REVIEW"))
                .andExpect(jsonPath("$.data.enabledInterviewTypes.length()").value(2));

        mockMvc.perform(get("/api/v1/pipeline/stages")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[2]").value("TECHNICAL_REVIEW"));

        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .param("action", "SETTINGS_UPDATED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void operationalReportsComputeMetricsSafelyAndEnforceRoleScope() throws Exception {
        // Build deterministic multi-stage history for appA1: APPLIED (day -6) -> SCREENING (day -4) -> OFFER (day -2) -> HIRED (day 0)
        applicationHistoryRepository.deleteAll();
        LocalDateTime t0 = LocalDateTime.now().minusDays(6).withNano(0);
        jdbcTemplate.update("UPDATE applications SET applied_at = ? WHERE id = ?", Timestamp.valueOf(t0), appA1.getId());
        saveHistory(appA1, null, "APPLIED", t0);
        saveHistory(appA1, "APPLIED", "SCREENING", t0.plusDays(2));
        saveHistory(appA1, "SCREENING", "OFFER", t0.plusDays(4));
        saveHistory(appA1, "OFFER", "HIRED", t0.plusDays(6));
        appA1.setStatus("HIRED");
        applicationRepository.save(appA1);

        // Add 1 ACCEPTED and 1 DECLINED offer on jobA -> 50.0% acceptance rate
        saveOffer(appA1, recruiterAUser, OfferStatus.ACCEPTED);
        var otherCand = saveCandidate(saveUser("Second Cand", "second@ats.test", Role.CANDIDATE));
        Application appA2 = createApplication(jobA, otherCand, "OFFER", LocalDateTime.now().minusDays(3));
        saveOffer(appA2, recruiterAUser, OfferStatus.DECLINED);

        // Candidate and Interviewer cannot view operational reports -> 403
        mockMvc.perform(get("/api/v1/manage/reports/operational")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/manage/reports/operational")
                        .header(HttpHeaders.AUTHORIZATION, bearer(interviewerToken)))
                .andExpect(status().isForbidden());

        // Recruiter A cannot filter by Recruiter B's job -> 403
        mockMvc.perform(get("/api/v1/manage/reports/operational")
                        .param("jobId", String.valueOf(jobB.getId()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken)))
                .andExpect(status().isForbidden());

        // Recruiter A sees only owned jobA metrics (1 job, 2 apps, timeToHire ~6.0d, offer acceptance 50.0%)
        mockMvc.perform(get("/api/v1/manage/reports/operational")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalJobsInScope").value(1))
                .andExpect(jsonPath("$.data.totalApplications").value(2))
                .andExpect(jsonPath("$.data.timeToHire.totalHiredApplications").value(1))
                .andExpect(jsonPath("$.data.timeToHire.averageDays").value(6.0))
                .andExpect(jsonPath("$.data.offers.acceptedCount").value(1))
                .andExpect(jsonPath("$.data.offers.declinedCount").value(1))
                .andExpect(jsonPath("$.data.offers.acceptanceRateRespondedPercent").value(50.0));

        // Admin sees both companies' jobs (2 jobs, 3 apps total)
        mockMvc.perform(get("/api/v1/manage/reports/operational")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalJobsInScope").value(2))
                .andExpect(jsonPath("$.data.totalApplications").value(3));

        // Empty future date range returns zeroed pipeline without division-by-zero errors
        LocalDate future = LocalDate.now().plusYears(1);
        mockMvc.perform(get("/api/v1/manage/reports/operational")
                        .param("fromDate", future.toString())
                        .param("toDate", future.plusDays(7).toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalApplications").value(0))
                .andExpect(jsonPath("$.data.offers.acceptanceRateRespondedPercent").doesNotExist())
                .andExpect(jsonPath("$.data.timeToHire.averageDays").doesNotExist());
    }

    private Company saveCompany(String name) {
        Company c = new Company();
        c.setName(name);
        return companyRepository.save(c);
    }

    private User saveUser(String name, String email, Role role) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Password123!"));
        u.setRole(role);
        u.setActive(true);
        return userRepository.save(u);
    }

    private Recruiter saveRecruiter(User user, Company company) {
        Recruiter r = new Recruiter();
        r.setUser(user);
        r.setCompany(company);
        return recruiterRepository.save(r);
    }

    private com.ats.recruitment.entity.Candidate saveCandidate(User user) {
        var c = new com.ats.recruitment.entity.Candidate();
        c.setUser(user);
        c.setYearsOfExperience(3);
        return candidateRepository.save(c);
    }

    private Job createJob(Recruiter r, Company c, String title, JobStatus status) {
        Job j = new Job();
        j.setRecruiter(r);
        j.setCompany(c);
        j.setTitle(title);
        j.setDescription("Job description");
        j.setLocation("Remote");
        j.setEmploymentType(EmploymentType.FULL_TIME);
        j.setWorkMode(WorkMode.REMOTE);
        j.setStatus(status);
        return jobRepository.save(j);
    }

    private Application createApplication(Job job, com.ats.recruitment.entity.Candidate cand, String stage, LocalDateTime appliedAt) {
        Application app = new Application();
        app.setJob(job);
        app.setCandidate(cand);
        app.setStatus(stage);
        app.setMatchPercentage(new BigDecimal("80.00"));
        Application saved = applicationRepository.save(app);
        jdbcTemplate.update("UPDATE applications SET applied_at = ? WHERE id = ?", Timestamp.valueOf(appliedAt), saved.getId());
        saveHistory(saved, null, stage, appliedAt);
        return applicationRepository.findWithDetailsById(saved.getId()).orElse(saved);
    }

    private void saveHistory(Application app, String from, String to, LocalDateTime at) {
        ApplicationStatusHistory h = new ApplicationStatusHistory();
        h.setApplication(app);
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setChangedByUser(recruiterAUser);
        ApplicationStatusHistory saved = applicationHistoryRepository.save(h);
        jdbcTemplate.update("UPDATE application_status_history SET changed_at = ? WHERE id = ?", Timestamp.valueOf(at), saved.getId());
    }

    private void saveOffer(Application app, User actor, OfferStatus status) {
        Offer offer = new Offer();
        offer.setApplication(app);
        offer.setCreatedByUser(actor);
        offer.setUpdatedByUser(actor);
        offer.setJobTitle(app.getJob().getTitle());
        offer.setCompensationAmount(new BigDecimal("130000"));
        offer.setCompensationCurrency("USD");
        offer.setEmploymentType(EmploymentType.FULL_TIME);
        offer.setWorkMode(WorkMode.REMOTE);
        offer.setStartDate(LocalDate.now().plusDays(15));
        offer.setExpirationDate(LocalDate.now().plusDays(5));
        offer.setStatus(status);
        offer.setSentAt(LocalDateTime.now().minusDays(1));
        offerRepository.save(offer);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
