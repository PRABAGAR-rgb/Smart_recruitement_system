package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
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

import java.time.LocalDate;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_recruiter_jobs_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/recruiter-jobs-resumes"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecruiterJobManagementIntegrationTest {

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

    private String recruiter1Token;
    private String recruiter2Token;
    private String companyAdminToken;
    private String candidateToken;
    private String interviewerToken;
    private Recruiter recruiter1;
    private Recruiter recruiter2;
    private User interviewerUser;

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
        resumeRepository.deleteAll();
        companyAdminRepository.deleteAll();
        recruiterRepository.deleteAll();
        candidateRepository.deleteAll();
        companyRepository.deleteAll();
        userRepository.deleteAll();

        Company company = new Company();
        company.setName("Northstar Tech");
        company.setIndustry("Software");
        company.setLocation("Bengaluru");
        company.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        company.setActive(true);
        company = companyRepository.save(company);

        User r1User = createUser("Recruiter One", "r1@northstar.test", Role.RECRUITER);
        User r2User = createUser("Recruiter Two", "r2@northstar.test", Role.RECRUITER);
        interviewerUser = createUser("Panel Interviewer", "panel@northstar.test", Role.INTERVIEWER);
        User candUser = createUser("Candidate User", "cand@northstar.test", Role.CANDIDATE);

        recruiter1 = new Recruiter();
        recruiter1.setUser(r1User);
        recruiter1.setCompany(company);
        recruiter1.setJobTitle("Talent Lead");
        recruiter1 = recruiterRepository.save(recruiter1);

        recruiter2 = new Recruiter();
        recruiter2.setUser(r2User);
        recruiter2.setCompany(company);
        recruiter2.setJobTitle("HR Specialist");
        recruiter2 = recruiterRepository.save(recruiter2);

        User companyAdminUser = createUser("Company Admin", "cadmin@novatech.test", Role.COMPANY_ADMIN);
        com.ats.recruitment.entity.CompanyAdmin ca = new com.ats.recruitment.entity.CompanyAdmin();
        ca.setUser(companyAdminUser);
        ca.setCompany(company);
        companyAdminRepository.save(ca);

        recruiter1Token = jwtService.generateToken(r1User);
        recruiter2Token = jwtService.generateToken(r2User);
        companyAdminToken = jwtService.generateToken(companyAdminUser);
        interviewerToken = jwtService.generateToken(interviewerUser);
        candidateToken = jwtService.generateToken(candUser);
    }

    @Test
    void recruiterGuidedCreatePreviewLifecycleDuplicateSearchAndPermissions() throws Exception {
        LocalDate openDate = LocalDate.now();
        LocalDate closeDate = openDate.plusDays(21);

        // Validation: closing date before or equal to opening date is rejected
        mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Invalid Date Job",
                                  "description": "This has an invalid date window for verification.",
                                  "location": "Bengaluru",
                                  "employmentType": "FULL_TIME",
                                  "openingDate": "%s",
                                  "applicationDeadline": "%s"
                                }
                                """.formatted(openDate, openDate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Closing date must be after the opening date."));

        // Create guided opening as Draft
        MvcResult createRes = mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Staff Java Engineer",
                                  "description": "Design resilient recruitment platform APIs and data pipelines.",
                                  "department": "Engineering",
                                  "location": "Bengaluru, India",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "HYBRID",
                                  "minSalary": 120000,
                                  "maxSalary": 160000,
                                  "currency": "USD",
                                  "salaryPeriod": "ANNUAL",
                                  "salaryNegotiable": true,
                                  "headcount": 3,
                                  "hiringManager": "Ananya Rao",
                                  "responsibilities": "Architect microservices and mentor engineers.",
                                  "qualifications": "B.Tech or equivalent systems engineering background.",
                                  "benefits": "Medical cover, flexible remote days.",
                                  "experienceLevel": "Senior (5+ yrs)",
                                  "minExperience": 5,
                                  "maxExperience": 10,
                                  "requiredSkills": ["Java", "Spring Boot"],
                                  "preferredSkills": ["Docker"],
                                  "openingDate": "%s",
                                  "applicationDeadline": "%s",
                                  "screeningQuestions": ["Do you have Java 21+ experience?"],
                                  "requiredDocuments": ["Resume (PDF)", "Cover Letter"],
                                  "assignedRecruiterIds": [%d],
                                  "assignedInterviewerIds": [%d],
                                  "publishImmediately": false
                                }
                                """.formatted(openDate, closeDate, recruiter2.getId(), interviewerUser.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.vacancies").value(3))
                .andExpect(jsonPath("$.data.hiringManager").value("Ananya Rao"))
                .andExpect(jsonPath("$.data.screeningQuestions[0]").value("Do you have Java 21+ experience?"))
                .andExpect(jsonPath("$.data.requiredDocuments", hasItem("Cover Letter")))
                .andReturn();

        JsonNode created = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data");
        long jobId = created.path("id").asLong();

        // Candidate preview available for draft owner
        mockMvc.perform(get("/api/v1/manage/jobs/" + jobId + "/preview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.benefits").value("Medical cover, flexible remote days."));

        // Lifecycle transitions: submit approval -> recruiter blocked from self-publish -> admin approves -> pause -> reopen -> fill -> close -> archive
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/submit-approval")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"));

        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/company-admin/jobs/" + jobId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + companyAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/pause")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAUSED"));

        // Paused job is hidden from public discovery
        mockMvc.perform(get("/api/v1/jobs/" + jobId))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/reopen")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/fill")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FILLED"));

        // Duplicate creates a new DRAFT copy preserving details
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/duplicate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.title", endsWith("(Copy)")))
                .andExpect(jsonPath("$.data.vacancies").value(3))
                .andExpect(jsonPath("$.data.screeningQuestions[0]").value("Do you have Java 21+ experience?"));

        // Search & filter
        mockMvc.perform(get("/api/v1/manage/jobs?status=DRAFT&department=Engineering&workMode=HYBRID")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        // Close and Archive
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/close")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"));

        // Team options endpoint works for Recruiter
        mockMvc.perform(get("/api/v1/manage/jobs/team-options")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyName").value("Northstar Tech"));

        // Permission restrictions: Candidate, Interviewer, and non-owner Recruiter blocked (403)
        mockMvc.perform(get("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/duplicate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter2Token))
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
}
