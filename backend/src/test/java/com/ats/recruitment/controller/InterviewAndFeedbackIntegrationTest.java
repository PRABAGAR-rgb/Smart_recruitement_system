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
import com.ats.recruitment.repository.InterviewFeedbackRepository;
import com.ats.recruitment.repository.InterviewHistoryRepository;
import com.ats.recruitment.repository.InterviewRepository;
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

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_phase5_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/phase5-resumes"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InterviewAndFeedbackIntegrationTest {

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
    @Autowired private ApplicationStatusHistoryRepository applicationHistoryRepository;
    @Autowired private ApplicationNoteRepository noteRepository;
    @Autowired private InterviewRepository interviewRepository;
    @Autowired private InterviewHistoryRepository interviewHistoryRepository;
    @Autowired private InterviewFeedbackRepository feedbackRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private String recruiterAToken;
    private String recruiterBToken;
    private String interviewerToken;
    private String unassignedInterviewerToken;
    private String candidateToken;

    private Long recruiterBUserId;
    private Long interviewerUserId;
    private Long applicationId;

    @SuppressWarnings("unused")
    @BeforeEach
    void setUp() throws Exception {
        feedbackRepository.deleteAll();
        interviewHistoryRepository.deleteAll();
        interviewRepository.deleteAll();
        notificationRepository.deleteAll();
        noteRepository.deleteAll();
        applicationHistoryRepository.deleteAll();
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
        acme.setName("Acme Hiring");
        acme = companyRepository.save(acme);

        Company beta = new Company();
        beta.setName("Beta Corp");
        beta = companyRepository.save(beta);

        User recAUser = createUser("Recruiter Alpha", "reca@acme.test", Role.RECRUITER);
        Recruiter recA = new Recruiter();
        recA.setUser(recAUser);
        recA.setCompany(acme);
        recruiterRepository.save(recA);
        recruiterAToken = jwtService.generateToken(recAUser);

        User recBUser = createUser("Recruiter Beta", "recb@beta.test", Role.RECRUITER);
        Recruiter recB = new Recruiter();
        recB.setUser(recBUser);
        recB.setCompany(beta);
        recruiterRepository.save(recB);
        recruiterBUserId = recBUser.getId();
        recruiterBToken = jwtService.generateToken(recBUser);

        User interviewer = createUser("Principal Eng", "panel1@acme.test", Role.INTERVIEWER);
        interviewerUserId = interviewer.getId();
        interviewerToken = jwtService.generateToken(interviewer);

        User otherInterviewer = createUser("Staff Eng", "panel2@acme.test", Role.INTERVIEWER);
        unassignedInterviewerToken = jwtService.generateToken(otherInterviewer);

        candidateToken = registerCandidate("Priya Nair", "priya@cand.test");

        mockMvc.perform(multipart("/api/v1/candidate/resumes")
                        .file(new MockMultipartFile(
                                "file",
                                "priya-cv.pdf",
                                "application/pdf",
                                "%PDF-1.4\n%Sample\n%%EOF".getBytes(java.nio.charset.StandardCharsets.US_ASCII)
                        ))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isCreated());

        long jobId = createPublishedJob(recruiterAToken, "Staff Java Engineer");
        applicationId = applyToJob(candidateToken, jobId);
    }

    @Test
    void schedulingValidatesPermissionsDatesTimeZonesAndPreservesApplicationOnFailure() throws Exception {
        String futureDateTime = LocalDateTime.now().plusDays(5).withSecond(0).withNano(0)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));

        // Candidate cannot schedule interviews
        mockMvc.perform(post("/api/v1/manage/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildScheduleJson(applicationId, futureDateTime, "Asia/Kolkata", interviewerUserId)))
                .andExpect(status().isForbidden());

        // Recruiter B cannot schedule on Recruiter A's application
        mockMvc.perform(post("/api/v1/manage/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildScheduleJson(applicationId, futureDateTime, "Asia/Kolkata", interviewerUserId)))
                .andExpect(status().isForbidden());

        // Recruiter A cannot assign an external company recruiter as interviewer
        mockMvc.perform(post("/api/v1/manage/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildScheduleJson(applicationId, futureDateTime, "Asia/Kolkata", recruiterBUserId)))
                .andExpect(status().isForbidden());

        // Past date rejected cleanly and application remains in APPLIED
        String pastDateTime = LocalDateTime.now().minusDays(2)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
        mockMvc.perform(post("/api/v1/manage/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildScheduleJson(applicationId, pastDateTime, "Asia/Kolkata", interviewerUserId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("APPLIED"));

        // Invalid time zone rejected cleanly
        mockMvc.perform(post("/api/v1/manage/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildScheduleJson(applicationId, futureDateTime, "Mars/Olympus", interviewerUserId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void interviewLifecycleNotifiesParticipantsAndKeepsNotesAndFeedbackPrivate() throws Exception {
        String firstSlot = LocalDateTime.now().plusDays(4).withSecond(0).withNano(0)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
        String secondSlot = LocalDateTime.now().plusDays(7).withSecond(0).withNano(0)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));

        // Online interview without meetingLinkOrLocation is rejected without sending notifications
        mockMvc.perform(post("/api/v1/manage/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "applicationId": %d,
                                  "title": "Missing Link Round",
                                  "interviewType": "ONLINE",
                                  "scheduledAtLocal": "%s",
                                  "timeZone": "Asia/Kolkata",
                                  "durationMinutes": 45,
                                  "interviewerUserIds": [%d]
                                }
                                """.formatted(applicationId, firstSlot, interviewerUserId)))
                .andExpect(status().isBadRequest());

        // Schedule interview (Asia/Calcutta alias normalizes to Asia/Kolkata and formats as IST (UTC+05:30))
        MvcResult createRes = mockMvc.perform(post("/api/v1/manage/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildScheduleJson(applicationId, firstSlot, "Asia/Calcutta", interviewerUserId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.timeZone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.data.scheduledDisplay", org.hamcrest.Matchers.containsString("IST (UTC+05:30)")))
                .andExpect(jsonPath("$.data.applicationStatus").value("INTERVIEW"))
                .andExpect(jsonPath("$.data.history.length()").value(1))
                .andReturn();

        // Retrying the exact same schedule returns 409 Conflict and prevents duplicate notifications
        mockMvc.perform(post("/api/v1/manage/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildScheduleJson(applicationId, firstSlot, "Asia/Kolkata", interviewerUserId)))
                .andExpect(status().isConflict());

        long interviewId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Candidate notifications include IST & instructions, never internal notes
        MvcResult candNotifsAfterSchedule = mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications.length()").value(1))
                .andReturn();
        String candNotifBody = candNotifsAfterSchedule.getResponse().getContentAsString();
        assertTrue(candNotifBody.contains("IST (UTC+05:30"));
        assertTrue(candNotifBody.contains("Asia/Kolkata"));
        assertFalse(candNotifBody.contains("INTERNAL_PANEL_NOTE_ONLY"));

        // Interviewer sees assigned interview and notification
        mockMvc.perform(get("/api/v1/interviews/assigned")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(interviewId));

        mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications.length()").value(1));

        // Unassigned interviewer & Candidate cannot view staff interview detail or submit feedback
        mockMvc.perform(get("/api/v1/interviews/" + interviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unassignedInterviewerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/interviews/" + interviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        String feedbackBody = """
                {
                  "overallRating": 5,
                  "technicalRating": 5,
                  "communicationRating": 4,
                  "problemSolvingRating": 5,
                  "recommendation": "STRONG_HIRE",
                  "strengths": "Deep Java concurrency knowledge",
                  "concerns": "None noted",
                  "summaryComments": "PRIVATE_SCORECARD_STRONG_YES"
                }
                """;

        mockMvc.perform(put("/api/v1/interviews/" + interviewId + "/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unassignedInterviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feedbackBody))
                .andExpect(status().isForbidden());

        // Assigned interviewer submits feedback, then updates it
        mockMvc.perform(put("/api/v1/interviews/" + interviewId + "/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feedbackBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.feedbacks.length()").value(1))
                .andExpect(jsonPath("$.data.feedbacks[0].recommendation").value("STRONG_HIRE"));

        // Recruiter sees submitted feedback on managed interviews
        mockMvc.perform(get("/api/v1/manage/applications/" + applicationId + "/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].feedbacks[0].summaryComments").value("PRIVATE_SCORECARD_STRONG_YES"));

        // Reschedule interview -> status RESCHEDULED, history grows, notifications sent
        mockMvc.perform(put("/api/v1/manage/interviews/" + interviewId + "/reschedule")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "scheduledAtLocal": "%s",
                                  "timeZone": "America/New_York",
                                  "durationMinutes": 60,
                                  "meetingLinkOrLocation": "https://meet.example.com/updated",
                                  "reason": "Panelist conflict"
                                }
                                """.formatted(secondSlot)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESCHEDULED"))
                .andExpect(jsonPath("$.data.timeZone").value("America/New_York"))
                .andExpect(jsonPath("$.data.history.length()").value(2));

        // Candidate view shows interview & instructions, NEVER internalNotes or private feedback
        MvcResult candInterviewsRes = mockMvc.perform(get("/api/v1/candidate/interviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].status").value("RESCHEDULED"))
                .andExpect(jsonPath("$.data[0].timeZone").value("America/New_York"))
                .andExpect(jsonPath("$.data[0].internalNotes").doesNotExist())
                .andExpect(jsonPath("$.data[0].feedbacks").doesNotExist())
                .andReturn();
        String candInterviewJson = candInterviewsRes.getResponse().getContentAsString();
        assertFalse(candInterviewJson.contains("INTERNAL_PANEL_NOTE_ONLY"));
        assertFalse(candInterviewJson.contains("PRIVATE_SCORECARD_STRONG_YES"));

        // Cancel interview -> status CANCELLED, notifications sent, subsequent reschedule & feedback blocked
        mockMvc.perform(post("/api/v1/manage/interviews/" + interviewId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "Role paused"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.history.length()").value(3));

        mockMvc.perform(put("/api/v1/interviews/" + interviewId + "/feedback")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feedbackBody))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/manage/interviews/" + interviewId + "/reschedule")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "scheduledAtLocal": "%s",
                                  "timeZone": "UTC",
                                  "durationMinutes": 45
                                }
                                """.formatted(secondSlot)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications.length()").value(3));
    }

    private String buildScheduleJson(long appId, String localDt, String zone, long interviewerId) {
        return """
                {
                  "applicationId": %d,
                  "title": "Technical Architecture Round",
                  "interviewType": "ONLINE",
                  "scheduledAtLocal": "%s",
                  "timeZone": "%s",
                  "durationMinutes": 45,
                  "meetingLinkOrLocation": "https://meet.example.com/round1",
                  "candidateInstructions": "Join 5 minutes early with a working mic.",
                  "internalNotes": "INTERNAL_PANEL_NOTE_ONLY: Focus on distributed systems.",
                  "interviewerUserIds": [%d]
                }
                """.formatted(appId, localDt, zone, interviewerId);
    }

    private long createPublishedJob(String token, String title) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "description": "Design and build distributed recruitment services.",
                                  "department": "Engineering",
                                  "location": "Remote",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "REMOTE",
                                  "minExperience": 3,
                                  "requiredSkills": ["Java", "Spring Boot"],
                                  "publishImmediately": true
                                }
                                """.formatted(title)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    private long applyToJob(String token, long jobId) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobId": %d}
                                """.formatted(jobId)))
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
        return root.path("data").path("accessToken").stringValue();
    }
}
