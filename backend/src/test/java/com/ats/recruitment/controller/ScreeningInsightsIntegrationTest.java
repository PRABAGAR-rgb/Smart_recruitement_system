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
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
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

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_phase4_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/phase4-resumes",
        "app.upload.max-size-bytes=1048576"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ScreeningInsightsIntegrationTest {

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

    private String recruiterAToken;
    private String recruiterBToken;
    private String candidate1Token;
    private String candidate2Token;

    @BeforeEach
    @SuppressWarnings("unused")
    public void setUp() throws Exception {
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

        Company acme = new Company();
        acme.setName("Acme Insights");
        acme = companyRepository.save(acme);

        Company beta = new Company();
        beta.setName("Beta Systems");
        beta = companyRepository.save(beta);

        User recAUser = createUser("Recruiter One", "rec1@acme.test", Role.RECRUITER);
        Recruiter recA = new Recruiter();
        recA.setUser(recAUser);
        recA.setCompany(acme);
        recruiterRepository.save(recA);
        recruiterAToken = jwtService.generateToken(recAUser);

        User recBUser = createUser("Recruiter Two", "rec2@beta.test", Role.RECRUITER);
        Recruiter recB = new Recruiter();
        recB.setUser(recBUser);
        recB.setCompany(beta);
        recruiterRepository.save(recB);
        recruiterBToken = jwtService.generateToken(recBUser);

        candidate1Token = registerCandidate("Maya Sharma", "maya@cand.test");
        candidate2Token = registerCandidate("Alex Kim", "alex@cand.test");
    }

    @Test
    void resumeParsingHandlesValidAndCorruptPdfsAndCandidateCanCorrectProfile() throws Exception {
        byte[] pdfBytes = buildPdfBytes(List.of(
                "Backend Developer with 4 years of experience",
                "Technical Skills: Java, Spring Boot, MySQL",
                "Education: B.Tech in Computer Science",
                "Certification: Oracle Certified Java Developer"
        ));

        MvcResult uploadRes = mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(new MockMultipartFile("file", "maya-cv.pdf", "application/pdf", pdfBytes))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.parseStatus").value("PARSED"))
                .andExpect(jsonPath("$.data.detectedExperienceYears").value(4))
                .andExpect(jsonPath("$.data.extractedText").doesNotExist())
                .andReturn();

        long resumeId = objectMapper.readTree(uploadRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Candidate profile auto-populated with parsed skills & experience, editable by candidate
        mockMvc.perform(get("/api/v1/candidate/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.yearsOfExperience").value(4))
                .andExpect(jsonPath("$.data.skills.length()").value(4));

        mockMvc.perform(put("/api/v1/candidate/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Maya Sharma",
                                  "yearsOfExperience": 5,
                                  "education": "B.Tech Computer Science",
                                  "certifications": "AWS Certified Developer",
                                  "skills": ["Java", "Spring Boot", "Docker"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.yearsOfExperience").value(5))
                .andExpect(jsonPath("$.data.skills.length()").value(3));

        // Corrupt PDF replacement recovers gracefully without failing request
        byte[] corruptPdf = "%PDF-1.4\ncorrupt-binary-stream".getBytes(StandardCharsets.UTF_8);
        mockMvc.perform(multipart("/api/v1/candidate/resumes/" + resumeId + "/replace")
                        .file(new MockMultipartFile("file", "corrupt.pdf", "application/pdf", corruptPdf))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.parseStatus").value("FAILED"))
                .andExpect(jsonPath("$.data.fileName").value("corrupt.pdf"));
    }

    @Test
    void matchingScoresExplainRequirementsNeverAutoRejectAndIgnoreProtectedTraits() throws Exception {
        long jobId = createPublishedJob(recruiterAToken, "Java Cloud Engineer", 3,
                List.of("Java", "Spring Boot", "Kubernetes"));

        // Candidate 1: matches Java + Spring Boot (missing Kubernetes), 4 yrs exp, B.Tech
        byte[] cand1Pdf = buildPdfBytes(List.of(
                "4 years of experience building Java and Spring Boot services",
                "Bachelor degree in Computer Science"
        ));
        mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(new MockMultipartFile("file", "cand1.pdf", "application/pdf", cand1Pdf))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isCreated());

        // Candidate 2: 0 matching skills, 0 experience -> uploads minimal PDF and must still enter APPLIED (never auto-rejected)
        mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(new MockMultipartFile(
                                "file",
                                "cand2.pdf",
                                "application/pdf",
                                "%PDF-1.4\n%Blank\n%%EOF".getBytes(StandardCharsets.US_ASCII)
                        ))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate2Token))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": %d}
                                """.formatted(jobId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("APPLIED"));

        mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": %d}
                                """.formatted(jobId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("APPLIED"));

        // Recruiter sorts by match_desc and filters by minMatch
        MvcResult appsResult = mockMvc.perform(get("/api/v1/manage/jobs/" + jobId + "/applications")
                        .param("sortBy", "match_desc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].candidate.fullName").value("Maya Sharma"))
                .andExpect(jsonPath("$.data[0].matchInsight.matchedSkills.length()").value(2))
                .andExpect(jsonPath("$.data[0].matchInsight.missingSkills[0]").value("Kubernetes"))
                .andExpect(jsonPath("$.data[0].matchInsight.advisoryNote").isNotEmpty())
                .andExpect(jsonPath("$.data[1].status").value("APPLIED"))
                .andReturn();

        BigDecimal initialScore = new BigDecimal(
                objectMapper.readTree(appsResult.getResponse().getContentAsString())
                        .path("data").get(0).path("matchInsight").path("matchPercentage").asString()
        );
        long cand1AppId = objectMapper.readTree(appsResult.getResponse().getContentAsString())
                .path("data").get(0).path("id").asLong();

        // Changing protected/non-qualification fields (location, phone, fullName) must not change match score
        mockMvc.perform(put("/api/v1/candidate/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Different Name",
                                  "location": "Other City",
                                  "phone": "9999999999",
                                  "yearsOfExperience": 4,
                                  "skills": ["Java", "Spring Boot"]
                                }
                                """))
                .andExpect(status().isOk());

        MvcResult recalcRes = mockMvc.perform(post("/api/v1/manage/applications/" + cand1AppId + "/recalculate-match")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andReturn();
        BigDecimal afterScore = new BigDecimal(
                objectMapper.readTree(recalcRes.getResponse().getContentAsString())
                        .path("data").path("matchInsight").path("matchPercentage").asString()
        );
        assertEquals(0, initialScore.compareTo(afterScore));

        mockMvc.perform(get("/api/v1/manage/jobs/" + jobId + "/applications")
                        .param("minMatch", "50")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void recruiterAnalyticsAndNotificationsEnforceAuthorizationAndReadState() throws Exception {
        long jobAId = createPublishedJob(recruiterAToken, "Data Engineer", 2, List.of("Python", "SQL"));
        long jobBId = createPublishedJob(recruiterBToken, "Security Analyst", 2, List.of("Linux"));

        mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(new MockMultipartFile(
                                "file",
                                "cand1-analytics.pdf",
                                "application/pdf",
                                "%PDF-1.4\n%Sample\n%%EOF".getBytes(StandardCharsets.US_ASCII)
                        ))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isCreated());

        // Candidate 1 applies to Recruiter A's job -> triggers NEW_APPLICATION notification for Recruiter A
        MvcResult appRes = mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": %d}
                                """.formatted(jobAId)))
                .andExpect(status().isCreated())
                .andReturn();
        long appId = objectMapper.readTree(appRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Recruiter A moves application to INTERVIEW then HIRED with an internal note
        String secretNote = "PRIVATE_INTERNAL_NOTE_DO_NOT_LEAK";
        mockMvc.perform(patch("/api/v1/manage/applications/" + appId + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stage": "INTERVIEW", "internalNote": "%s"}
                                """.formatted(secretNote)))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/manage/applications/" + appId + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stage": "HIRED"}
                                """))
                .andExpect(status().isOk());

        // Recruiter A analytics shows only Recruiter A's job & 1 hired application
        mockMvc.perform(get("/api/v1/manage/analytics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalJobs").value(1))
                .andExpect(jsonPath("$.data.openJobs").value(1))
                .andExpect(jsonPath("$.data.totalApplications").value(1))
                .andExpect(jsonPath("$.data.hiredCount").value(1))
                .andExpect(jsonPath("$.data.averageTimeToHireDays").isNumber())
                .andExpect(jsonPath("$.data.recentActivity.length()").value(3));

        // Recruiter A cannot filter analytics by Recruiter B's job; Candidate cannot access analytics
        mockMvc.perform(get("/api/v1/manage/analytics")
                        .param("jobId", String.valueOf(jobBId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/manage/analytics")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isForbidden());

        // Candidate sees 2 notifications (INTERVIEW + HIRED), never sees secretNote, can mark read
        MvcResult candNotifRes = mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(2))
                .andExpect(jsonPath("$.data.notifications.length()").value(2))
                .andReturn();

        String rawNotifJson = candNotifRes.getResponse().getContentAsString();
        assertFalse(rawNotifJson.contains(secretNote));
        long firstNotifId = objectMapper.readTree(rawNotifJson)
                .path("data").path("notifications").get(0).path("id").asLong();

        // Candidate 2 cannot mark Candidate 1's notification as read
        mockMvc.perform(patch("/api/v1/notifications/" + firstNotifId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate2Token))
                .andExpect(status().isForbidden());

        // Candidate 1 marks one read, then marks all read
        mockMvc.perform(patch("/api/v1/notifications/" + firstNotifId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));

        mockMvc.perform(patch("/api/v1/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidate1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(0));

        // Recruiter A received NEW_APPLICATION notification
        MvcResult recNotifRes = mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(1))
                .andReturn();
        assertTrue(recNotifRes.getResponse().getContentAsString().contains("NEW_APPLICATION"));
    }

    private long createPublishedJob(String token, String title, int minExp, List<String> skills) throws Exception {
        String skillsJson = objectMapper.writeValueAsString(skills);
        MvcResult res = mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "description": "Looking for an engineer with a bachelor degree in computer science.",
                                  "department": "Engineering",
                                  "location": "Remote",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "REMOTE",
                                  "minExperience": %d,
                                  "requiredSkills": %s,
                                  "publishImmediately": true
                                }
                                """.formatted(title, minExp, skillsJson)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("id").asLong();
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

    private static byte[] buildPdfBytes(List<String> lines) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                stream.newLineAtOffset(50, 720);
                for (String line : lines) {
                    stream.showText(line);
                    stream.newLineAtOffset(0, -18);
                }
                stream.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }
}
