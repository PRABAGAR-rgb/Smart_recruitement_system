package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.ApplicationNoteRepository;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CandidateSkillRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.ResumeRepository;
import com.ats.recruitment.repository.SkillRepository;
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
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_phase3_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/phase3-resumes",
        "app.upload.max-size-bytes=1048576"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecruitmentWorkflowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private CandidateSkillRepository candidateSkillRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private SkillRepository skillRepository;
    @Autowired private ResumeRepository resumeRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private ApplicationStatusHistoryRepository historyRepository;
    @Autowired private ApplicationNoteRepository noteRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private String adminToken;
    private String recruiterAToken;
    private String recruiterBToken;
    private String candidate1Token;
    private String candidate2Token;

        @SuppressWarnings("unused")
        @BeforeEach
    void setUp() throws Exception {
        notificationRepository.deleteAll();
        noteRepository.deleteAll();
        historyRepository.deleteAll();
        applicationRepository.deleteAll();
        resumeRepository.deleteAll();
        candidateSkillRepository.deleteAll();
        jobRepository.deleteAll();
        skillRepository.deleteAll();
        recruiterRepository.deleteAll();
        candidateRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        User admin = createUser("Admin User", "admin@ats.test", Role.ADMIN);
        adminToken = jwtService.generateToken(admin);

        Company acme = new Company();
        acme.setName("Acme Cloud");
        acme.setIndustry("Software");
        acme = companyRepository.save(acme);

        Company beta = new Company();
        beta.setName("Beta Labs");
        beta.setIndustry("AI");
        beta = companyRepository.save(beta);

        User recAUser = createUser("Recruiter Alpha", "recruiter.a@acme.test", Role.RECRUITER);
        Recruiter recA = new Recruiter();
        recA.setUser(recAUser);
        recA.setCompany(acme);
        recA.setJobTitle("Lead Recruiter");
        recruiterRepository.save(recA);
        recruiterAToken = jwtService.generateToken(recAUser);

        User recBUser = createUser("Recruiter Beta", "recruiter.b@beta.test", Role.RECRUITER);
        Recruiter recB = new Recruiter();
        recB.setUser(recBUser);
        recB.setCompany(beta);
        recB.setJobTitle("HR Manager");
        recruiterRepository.save(recB);
        recruiterBToken = jwtService.generateToken(recBUser);

        candidate1Token = registerCandidate("Candidate One", "cand1@ats.test");
        candidate2Token = registerCandidate("Candidate Two", "cand2@ats.test");
    }

    @Test
    void recruiterOwnershipAndJobLifecyclePermissionsAreEnforced() throws Exception {
        String createPayload = """
                {
                  "title": "Senior Backend Engineer",
                  "description": "Build scalable Spring Boot microservices and REST APIs.",
                  "department": "Engineering",
                  "location": "Remote",
                  "employmentType": "FULL_TIME",
                  "workMode": "REMOTE",
                  "minExperience": 4,
                  "requiredSkills": ["Java", "Spring Boot", "MySQL"],
                  "applicationDeadline": "%s",
                  "publishImmediately": false
                }
                """.formatted(LocalDate.now().plusDays(30));

        // Candidate cannot create jobs
        mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isForbidden());

        // Recruiter A creates a DRAFT job
        MvcResult createResult = mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.department").value("Engineering"))
                .andReturn();

        long jobId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // DRAFT job is hidden from public job listings
        mockMvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // Recruiter B cannot publish or edit Recruiter A's job
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterBToken))
                .andExpect(status().isForbidden());

        // Recruiter A publishes the job -> now searchable publicly
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        mockMvc.perform(get("/api/v1/jobs")
                        .param("q", "Backend")
                        .param("skill", "Spring Boot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Senior Backend Engineer"));

        // Admin can close and archive any job; archived jobs cannot be edited
        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/close")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(post("/api/v1/manage/jobs/" + jobId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"));

        mockMvc.perform(put("/api/v1/manage/jobs/" + jobId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resumeValidationAndPrivateDownloadAuthorizationWorkCorrectly() throws Exception {
        // Reject fake PDF without %PDF- signature
        MockMultipartFile fakePdf = new MockMultipartFile(
                "file", "malware.pdf", "application/pdf", "not-really-a-pdf".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(fakePdf)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isBadRequest());

        // Upload valid PDF resume
        byte[] validPdfBytes = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "../../resume-2026.pdf", "application/pdf", validPdfBytes
        );

        MvcResult uploadResult = mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(validPdf)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.fileName").value("resume-2026.pdf"))
                .andExpect(jsonPath("$.data.primary").value(true))
                .andExpect(jsonPath("$.data.storedFilePath").doesNotExist())
                .andReturn();

        long resumeId = objectMapper.readTree(uploadResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Candidate 1 can download own resume
        mockMvc.perform(get("/api/v1/resumes/" + resumeId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Unauthenticated, Candidate 2, and unrelated Recruiter B cannot download
        mockMvc.perform(get("/api/v1/resumes/" + resumeId + "/download"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/resumes/" + resumeId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate2Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/resumes/" + resumeId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterBToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void applicationSubmissionPreventsDuplicatesTracksHistoryAndHidesPrivateNotesFromCandidates() throws Exception {
        // Recruiter A publishes a job
        MvcResult jobRes = mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Product Designer",
                                  "description": "Design candidate and recruiter workflows end-to-end.",
                                  "department": "Design",
                                  "location": "Bengaluru",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "HYBRID",
                                  "minExperience": 2,
                                  "requiredSkills": ["Figma", "Design Systems"],
                                  "publishImmediately": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long jobId = objectMapper.readTree(jobRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Candidate 1 uploads a resume
        byte[] validPdfBytes = "%PDF-1.4\n%Sample\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        MvcResult resumeRes = mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(new MockMultipartFile("file", "designer-cv.pdf", "application/pdf", validPdfBytes))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isCreated())
                .andReturn();
        long resumeId = objectMapper.readTree(resumeRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Candidate 1 applies (resume-only)
        MvcResult applyRes = mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "jobId": %d,
                                  "resumeId": %d
                                }
                                """.formatted(jobId, resumeId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("APPLIED"))
                .andExpect(jsonPath("$.data.statusHistory.length()").value(1))
                .andReturn();
        long applicationId = objectMapper.readTree(applyRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Duplicate application to the same job is rejected with 409 Conflict
        mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "jobId": %d
                                }
                                """.formatted(jobId)))
                .andExpect(status().isConflict());

        // Now Recruiter A (owner of the job) can download the applicant's resume, while Recruiter B cannot
        mockMvc.perform(get("/api/v1/resumes/" + resumeId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/manage/jobs/" + jobId + "/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterBToken))
                .andExpect(status().isForbidden());

        // Unsupported pipeline stage is rejected
        mockMvc.perform(patch("/api/v1/manage/applications/" + applicationId + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stage": "INVALID_STAGE"}
                                """))
                .andExpect(status().isBadRequest());

        // Recruiter A advances stages with private internal notes
        String privateNoteText = "CONFIDENTIAL: Strong portfolio, verify salary expectation in round 2.";
        mockMvc.perform(patch("/api/v1/manage/applications/" + applicationId + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "stage": "SCREENING",
                                  "internalNote": "%s"
                                }
                                """.formatted(privateNoteText)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SCREENING"))
                .andExpect(jsonPath("$.data.statusHistory.length()").value(2))
                .andExpect(jsonPath("$.data.internalNotes.length()").value(1));

        String standalonePrivateNote = "CONFIDENTIAL: Panelist confirmed interview availability.";
        mockMvc.perform(post("/api/v1/manage/applications/" + applicationId + "/notes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content": "%s"}
                                """.formatted(standalonePrivateNote)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.internalNotes.length()").value(2));

        // Candidate sees updated status & history, NEVER internal notes or internal comments
        MvcResult candidateAppsResult = mockMvc.perform(get("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("SCREENING"))
                .andExpect(jsonPath("$.data[0].statusHistory.length()").value(2))
                .andExpect(jsonPath("$.data[0].internalNotes").doesNotExist())
                .andExpect(jsonPath("$.data[0].statusHistory[1].internalComment").doesNotExist())
                .andReturn();

        String rawCandidateJson = candidateAppsResult.getResponse().getContentAsString();
        assertFalse(rawCandidateJson.contains("CONFIDENTIAL"));

        // Candidate 2 cannot inspect Candidate 1's application
        mockMvc.perform(get("/api/v1/candidate/applications/" + applicationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate2Token))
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
        return root.path("data").path("accessToken").asString();
    }
}
