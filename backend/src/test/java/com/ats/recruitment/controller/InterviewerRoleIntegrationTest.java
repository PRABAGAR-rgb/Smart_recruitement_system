package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.InterviewFeedbackRepository;
import com.ats.recruitment.repository.InterviewHistoryRepository;
import com.ats.recruitment.repository.InterviewRepository;
import com.ats.recruitment.repository.InterviewerRepository;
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
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.hamcrest.Matchers.containsString;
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
        "spring.datasource.url=jdbc:h2:mem:smart_ats_interviewer_role_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/interviewer-role-resumes"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InterviewerRoleIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private InterviewerRepository interviewerRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private ResumeRepository resumeRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private ApplicationStatusHistoryRepository applicationHistoryRepository;
    @Autowired private InterviewRepository interviewRepository;
    @Autowired private InterviewHistoryRepository interviewHistoryRepository;
    @Autowired private InterviewFeedbackRepository feedbackRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private String adminToken;
    private String recruiterToken;
    private String candidateToken;

    @BeforeEach
        @SuppressWarnings("unused")
    void setUp() throws Exception {
        feedbackRepository.deleteAll();
        interviewHistoryRepository.deleteAll();
        interviewRepository.deleteAll();
        notificationRepository.deleteAll();
        applicationHistoryRepository.deleteAll();
        applicationRepository.deleteAll();
        resumeRepository.deleteAll();
        jobRepository.deleteAll();
        interviewerRepository.deleteAll();
        recruiterRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        User admin = createUser("Super Admin", "superadmin@test.local", Role.SUPER_ADMIN);
        adminToken = jwtService.generateToken(admin);

        Company company = new Company();
        company.setName("Vertex Labs");
        company.setIndustry("Technology");
        company.setLocation("Bengaluru");
        company = companyRepository.save(company);

        User recUser = createUser("Riya Recruiter", "riya.recruiter@vertex.local", Role.RECRUITER);
        Recruiter recruiter = new Recruiter();
        recruiter.setUser(recUser);
        recruiter.setCompany(company);
        recruiter.setJobTitle("Lead Talent Partner");
        recruiterRepository.save(recruiter);
        recruiterToken = jwtService.generateToken(recUser);

        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Arjun Candidate",
                                  "email": "arjun.cand@test.local",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        candidateToken = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asString();
    }

    @Test
    void completeInterviewerWorkflowAndStrictSecurityIsolation() throws Exception {
        // 1. Admin provisions two INTERVIEWER accounts
        MvcResult intARes = mockMvc.perform(post("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Elena Architect",
                                  "email": "elena.int@vertex.local",
                                  "password": "Password123!",
                                  "role": "INTERVIEWER",
                                  "jobTitle": "Principal Architect",
                                  "department": "Engineering"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("INTERVIEWER"))
                .andReturn();
        long interviewerAId = objectMapper.readTree(intARes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Other Interviewer",
                                  "email": "other.int@vertex.local",
                                  "password": "Password123!",
                                  "role": "INTERVIEWER"
                                }
                                """))
                .andExpect(status().isCreated());

        String interviewerAToken = loginAndExtractToken("elena.int@vertex.local", "Password123!");
        String interviewerBToken = loginAndExtractToken("other.int@vertex.local", "Password123!");

        // 2. Interviewer manages own profile & profile photo; non-interviewers blocked
        mockMvc.perform(get("/api/v1/interviewer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/interviewer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Elena Architect",
                                  "phone": "+1-555-0188",
                                  "designation": "Staff Distributed Systems Engineer",
                                  "department": "Core Platform",
                                  "specialization": "Java, Spring Boot, Kafka",
                                  "yearsOfExperience": 9,
                                  "bio": "Focuses on architecture and concurrency."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.designation").value("Staff Distributed Systems Engineer"))
                .andExpect(jsonPath("$.data.specialization").value("Java, Spring Boot, Kafka"))
                .andExpect(jsonPath("$.data.yearsOfExperience").value(9));

        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};
        MockMultipartFile validPng = new MockMultipartFile("file", "avatar.png", "image/png", pngHeader);
        mockMvc.perform(multipart("/api/v1/interviewer/profile/picture")
                        .file(validPng)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profilePicture").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")));

        mockMvc.perform(get("/api/v1/interviewer/profile/picture")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.IMAGE_PNG_VALUE));

        mockMvc.perform(delete("/api/v1/interviewer/profile/picture")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profilePicture").isEmpty());

        // 3. Recruiter creates job, Candidate uploads resume & applies, Recruiter shortlists (SCREENING)
        MvcResult jobRes = mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Senior Java Engineer",
                                  "description": "Build resilient ATS microservices.",
                                  "department": "Platform",
                                  "location": "Remote",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "REMOTE",
                                  "minExperience": 4,
                                  "requiredSkills": ["Java", "Spring Boot"],
                                  "publishImmediately": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long jobId = objectMapper.readTree(jobRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        MockMultipartFile pdfFile = new MockMultipartFile(
                "file",
                "arjun-resume.pdf",
                "application/pdf",
                "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF".getBytes(StandardCharsets.UTF_8)
        );
        MvcResult resumeRes = mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(pdfFile)
                        .param("primary", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isCreated())
                .andReturn();
        long resumeId = objectMapper.readTree(resumeRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        MvcResult appRes = mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": %d, "resumeId": %d}
                                """.formatted(jobId, resumeId)))
                .andExpect(status().isCreated())
                .andReturn();
        long applicationId = objectMapper.readTree(appRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(patch("/api/v1/manage/applications/" + applicationId + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stage": "SCREENING", "internalNote": "Strong resume shortlist"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SCREENING"));

        // 4. Recruiter schedules Technical round assigned to Interviewer A
        String scheduledSlot = LocalDateTime.now().plusDays(2).withHour(11).withMinute(0).withSecond(0).withNano(0)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
        MvcResult interviewRes = mockMvc.perform(post("/api/v1/manage/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "applicationId": %d,
                                  "title": "System Design Round",
                                  "interviewType": "ONLINE",
                                  "roundType": "TECHNICAL",
                                  "scheduledAtLocal": "%s",
                                  "timeZone": "Asia/Kolkata",
                                  "durationMinutes": 60,
                                  "meetingLinkOrLocation": "https://meet.example.com/sysdesign",
                                  "interviewerUserIds": [%d]
                                }
                                """.formatted(applicationId, scheduledSlot, interviewerAId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.roundType").value("TECHNICAL"))
                .andReturn();
        long interviewId = objectMapper.readTree(interviewRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 5. Interviewer A views dashboard, filters assigned interviews, reads resume & job details
        mockMvc.perform(get("/api/v1/interviews/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAssigned").value(1))
                .andExpect(jsonPath("$.data.upcomingCount").value(1))
                .andExpect(jsonPath("$.data.pendingFeedbackCount").value(1));

        mockMvc.perform(get("/api/v1/interviews/assigned")
                        .param("q", "Arjun")
                        .param("status", "SCHEDULED")
                        .param("interviewType", "ONLINE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].jobDescription").value("Build resilient ATS microservices."))
                .andExpect(jsonPath("$.data[0].requiredSkills.length()").value(2))
                .andExpect(jsonPath("$.data[0].resumeId").value(resumeId));

        MvcResult downloadedResume = mockMvc.perform(get("/api/v1/resumes/" + resumeId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(downloadedResume.getResponse().getContentAsString().startsWith("%PDF-"));

        // 6. Interviewer B (unassigned) cannot access interview, status, feedback, or resume
        mockMvc.perform(get("/api/v1/interviews/" + interviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerBToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/interviews/" + interviewId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "IN_PROGRESS"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/resumes/" + resumeId + "/download")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerBToken))
                .andExpect(status().isForbidden());

        // Interviewer A cannot access admin, super-admin, company-admin, or recruiter job management endpoints
        mockMvc.perform(get("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/super-admin/overview").header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/company-admin/overview").header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        // 7. Interviewer A marks IN_PROGRESS -> COMPLETED, saves DRAFT, submits SELECT, locked afterwards
        mockMvc.perform(patch("/api/v1/interviews/" + interviewId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "IN_PROGRESS"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));

        mockMvc.perform(patch("/api/v1/interviews/" + interviewId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "COMPLETED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // Save draft (hidden from Recruiter)
        mockMvc.perform(put("/api/v1/interviews/" + interviewId + "/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "overallRating": 4,
                                  "technicalRating": 4,
                                  "communicationRating": 4,
                                  "problemSolvingRating": 4,
                                  "jobKnowledgeRating": 5,
                                  "recommendation": "HOLD",
                                  "summaryComments": "Initial draft notes",
                                  "draft": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.feedbacks[0].status").value("DRAFT"));

        mockMvc.perform(get("/api/v1/manage/applications/" + applicationId + "/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].feedbacks.length()").value(0));

        // Submit final evaluation -> Recruiter notified & sees feedback; locked against subsequent edit
        mockMvc.perform(put("/api/v1/interviews/" + interviewId + "/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "overallRating": 5,
                                  "technicalRating": 5,
                                  "communicationRating": 5,
                                  "problemSolvingRating": 5,
                                  "jobKnowledgeRating": 5,
                                  "recommendation": "SELECT",
                                  "strengths": "Strong architecture & Java depth",
                                  "concerns": "None",
                                  "summaryComments": "Recommend selecting candidate immediately.",
                                  "draft": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.feedbacks[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.feedbacks[0].recommendation").value("SELECT"))
                .andExpect(jsonPath("$.data.feedbacks[0].jobKnowledgeRating").value(5));

        mockMvc.perform(put("/api/v1/interviews/" + interviewId + "/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "overallRating": 1,
                                  "recommendation": "REJECT",
                                  "summaryComments": "Attempting unauthorized tamper",
                                  "draft": false
                                }
                                """))
                .andExpect(status().isForbidden());

        // Recruiter reviews feedback, received notification, and updates application stage to OFFER/HIRED
        mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications[0].title").value(containsString("Interview feedback submitted")));

        mockMvc.perform(get("/api/v1/manage/applications/" + applicationId + "/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].feedbacks[0].recommendation").value("SELECT"));

        mockMvc.perform(post("/api/v1/manage/applications/" + applicationId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decisionType": "HIRE", "internalReason": "Passed technical panel with SELECT"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.resultingStage").value("HIRED"));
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

    private String loginAndExtractToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asString();
    }
}
