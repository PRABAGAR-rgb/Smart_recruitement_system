package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.NotificationType;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.OfferStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.entity.WorkMode;
import com.ats.recruitment.repository.ApplicationNoteRepository;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.HiringDecisionRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.OfferHistoryRepository;
import com.ats.recruitment.repository.OfferRepository;
import com.ats.recruitment.repository.OnboardingHandoffRepository;
import com.ats.recruitment.repository.OnboardingTaskRepository;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;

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
        "spring.datasource.url=jdbc:h2:mem:smart_ats_phase6_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/phase6-resumes"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HiringOffersAndOnboardingIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private ApplicationStatusHistoryRepository applicationHistoryRepository;
    @Autowired private ApplicationNoteRepository applicationNoteRepository;
    @Autowired private HiringDecisionRepository hiringDecisionRepository;
    @Autowired private OfferRepository offerRepository;
    @Autowired private OfferHistoryRepository offerHistoryRepository;
    @Autowired private OnboardingHandoffRepository onboardingHandoffRepository;
    @Autowired private OnboardingTaskRepository onboardingTaskRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private String recruiterAToken;
    private String recruiterBToken;
    private String interviewerToken;
    private String candidateAToken;
    private String candidateBToken;

    private User recruiterAUser;
    private User candidateAUser;
    private Job recruiterAJob;
    private Application applicationA;
    private Candidate candidateB;

    @BeforeEach
        public void setUp() {
        onboardingTaskRepository.deleteAll();
        onboardingHandoffRepository.deleteAll();
        offerHistoryRepository.deleteAll();
        offerRepository.deleteAll();
        hiringDecisionRepository.deleteAll();
        notificationRepository.deleteAll();
        applicationNoteRepository.deleteAll();
        applicationHistoryRepository.deleteAll();
        applicationRepository.deleteAll();
        jobRepository.deleteAll();
        recruiterRepository.deleteAll();
        candidateRepository.deleteAll();
        companyRepository.deleteAll();
        userRepository.deleteAll();

        Company companyA = saveCompany("Acme Cloud");
        Company companyB = saveCompany("Other Corp");

        recruiterAUser = saveUser("Recruiter One", "recruiter1@acme.test", Role.RECRUITER);
        User recruiterBUser = saveUser("Recruiter Two", "recruiter2@other.test", Role.RECRUITER);
        User interviewerUser = saveUser("Tech Panelist", "interviewer@acme.test", Role.INTERVIEWER);
        candidateAUser = saveUser("Alice Candidate", "alice@example.test", Role.CANDIDATE);
        User candidateBUser = saveUser("Bob Candidate", "bob@example.test", Role.CANDIDATE);

        Recruiter recruiterA = saveRecruiter(recruiterAUser, companyA);
        saveRecruiter(recruiterBUser, companyB);
        Candidate candidateA = saveCandidate(candidateAUser);
        candidateB = saveCandidate(candidateBUser);

        recruiterAJob = new Job();
        recruiterAJob.setRecruiter(recruiterA);
        recruiterAJob.setCompany(companyA);
        recruiterAJob.setTitle("Senior Backend Engineer");
        recruiterAJob.setDescription("Build scalable ATS APIs.");
        recruiterAJob.setDepartment("Engineering");
        recruiterAJob.setLocation("Remote");
        recruiterAJob.setEmploymentType(EmploymentType.FULL_TIME);
        recruiterAJob.setWorkMode(WorkMode.REMOTE);
        recruiterAJob.setStatus(JobStatus.OPEN);
        recruiterAJob = jobRepository.save(recruiterAJob);

        applicationA = createApplication(recruiterAJob, candidateA, "APPLIED");

        recruiterAToken = jwtService.generateToken(recruiterAUser);
        recruiterBToken = jwtService.generateToken(recruiterBUser);
        interviewerToken = jwtService.generateToken(interviewerUser);
        candidateAToken = jwtService.generateToken(candidateAUser);
        candidateBToken = jwtService.generateToken(candidateBUser);
    }

    @Test
    void hiringDecisionPermissionsStageValidationAndPrivacyWork() throws Exception {
        // Unrelated recruiter, interviewer, and candidate cannot record decisions
        mockMvc.perform(post("/api/v1/manage/applications/{id}/decision", applicationA.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterBToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decisionType":"REJECT","internalReason":"Unauthorized"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/manage/applications/{id}/decision", applicationA.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(interviewerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decisionType":"KEEP_IN_STAGE","internalReason":"No staff access"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/manage/applications/{id}/decision", applicationA.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decisionType":"HIRE","internalReason":"Self hire attempt"}
                                """))
                .andExpect(status().isForbidden());

        // Direct HIRE from APPLIED stage is rejected by stage rules
        mockMvc.perform(post("/api/v1/manage/applications/{id}/decision", applicationA.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decisionType":"HIRE","internalReason":"Skip interviews"}
                                """))
                .andExpect(status().isBadRequest());

        // KEEP_IN_STAGE preserves stage and hides internal deliberation from candidate
        mockMvc.perform(post("/api/v1/manage/applications/{id}/decision", applicationA.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decisionType":"KEEP_IN_STAGE","internalReason":"SECRET_HOLD_REASON"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.decisionType").value("KEEP_IN_STAGE"))
                .andExpect(jsonPath("$.data.resultingStage").value("APPLIED"));

        String candidateAppsBody = mockMvc.perform(get("/api/v1/candidate/applications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(candidateAppsBody.contains("SECRET_HOLD_REASON"));

        // REJECT transitions stage, notifies candidate without leaking internalReason, and blocks subsequent decision
        mockMvc.perform(post("/api/v1/manage/applications/{id}/decision", applicationA.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decisionType":"REJECT","internalReason":"CONFIDENTIAL_REJECT_NOTE"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.resultingStage").value("REJECTED"));

        String candidateNotifJson = mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(candidateNotifJson.contains("CONFIDENTIAL_REJECT_NOTE"));

        mockMvc.perform(post("/api/v1/manage/applications/{id}/decision", applicationA.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decisionType":"KEEP_IN_STAGE","internalReason":"After finalization"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void offerLifecycleAcceptCreatesOnboardingHandoffAndNotifications() throws Exception {
        advanceToStage(applicationA, "INTERVIEW");

        LocalDate today = LocalDate.now();
        // Invalid offer: expiration date after start date -> 400
        mockMvc.perform(post("/api/v1/manage/offers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "applicationId": %d,
                                  "jobTitle": "Senior Backend Engineer",
                                  "compensationAmount": 140000,
                                  "compensationCurrency": "USD",
                                  "compensationFrequency": "ANNUAL",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "REMOTE",
                                  "startDate": "%s",
                                  "expirationDate": "%s",
                                  "terms": "Standard benefits",
                                  "internalNotes": "PRIVATE_OFFER_APPROVAL",
                                  "sendImmediately": false
                                }
                                """.formatted(applicationA.getId(), today.plusDays(10), today.plusDays(15))))
                .andExpect(status().isBadRequest());

        // Create DRAFT offer
        MvcResult createResult = mockMvc.perform(post("/api/v1/manage/offers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "applicationId": %d,
                                  "jobTitle": "Senior Backend Engineer",
                                  "compensationAmount": 145000,
                                  "compensationCurrency": "usd",
                                  "compensationFrequency": "ANNUAL",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "REMOTE",
                                  "startDate": "%s",
                                  "expirationDate": "%s",
                                  "terms": "20 days PTO + health plan",
                                  "internalNotes": "PRIVATE_BAND_NOTE",
                                  "sendImmediately": false
                                }
                                """.formatted(applicationA.getId(), today.plusDays(20), today.plusDays(7))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.compensationCurrency").value("USD"))
                .andReturn();

        Long offerId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Candidate must NOT see DRAFT offer
        mockMvc.perform(get("/api/v1/candidate/offers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // Update draft offer
        mockMvc.perform(put("/api/v1/manage/offers/{offerId}", offerId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "jobTitle": "Staff Backend Engineer",
                                  "compensationAmount": 155000,
                                  "compensationCurrency": "USD",
                                  "compensationFrequency": "ANNUAL",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "REMOTE",
                                  "startDate": "%s",
                                  "expirationDate": "%s",
                                  "terms": "Updated PTO + equity",
                                  "internalNotes": "PRIVATE_BAND_UPDATED"
                                }
                                """.formatted(today.plusDays(21), today.plusDays(10))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.jobTitle").value("Staff Backend Engineer"));

        // Send offer -> moves application to OFFER and notifies candidate & recruiter
        mockMvc.perform(post("/api/v1/manage/offers/{offerId}/send", offerId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"note":"Approved by VP"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SENT"))
                .andExpect(jsonPath("$.data.applicationStatus").value("OFFER"));

        // Other candidate B cannot view or accept Alice's offer (403)
        mockMvc.perform(get("/api/v1/candidate/offers/{offerId}", offerId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateBToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/candidate/offers/{offerId}/accept", offerId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateBToken)))
                .andExpect(status().isForbidden());

        // Candidate A sees SENT offer without private notes
        String candidateOffersJson = mockMvc.perform(get("/api/v1/candidate/offers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].jobTitle").value("Staff Backend Engineer"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(candidateOffersJson.contains("PRIVATE_BAND_UPDATED"));

        // Candidate A accepts offer -> HIRED, onboarding handoff created, notifications delivered
        mockMvc.perform(post("/api/v1/candidate/offers/{offerId}/accept", offerId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"note":"Excited to join!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));

        assertEquals("HIRED", applicationRepository.findById(applicationA.getId()).orElseThrow().getStatus());
        assertTrue(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(recruiterAUser.getId())
                .stream().anyMatch(n -> n.getType() == NotificationType.OFFER_ACCEPTED));
        assertTrue(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(recruiterAUser.getId())
                .stream().anyMatch(n -> n.getType() == NotificationType.ONBOARDING_CREATED));

        // Staff views onboarding handoff & updates internal summary notes + completes tasks
        MvcResult staffOnboardingRes = mockMvc.perform(get("/api/v1/manage/onboarding")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andReturn();

        JsonNode handoffNode = objectMapper.readTree(staffOnboardingRes.getResponse().getContentAsString())
                .path("data").get(0);
        Long handoffId = handoffNode.path("id").asLong();

        // Non-owning recruiter B cannot access onboarding handoff
        mockMvc.perform(get("/api/v1/manage/onboarding/{id}", handoffId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterBToken)))
                .andExpect(status().isForbidden());

        // Candidate cannot call staff onboarding endpoint
        mockMvc.perform(get("/api/v1/manage/onboarding")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken)))
                .andExpect(status().isForbidden());

        // Save private staff summary notes
        mockMvc.perform(put("/api/v1/manage/onboarding/{id}", handoffId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetStartDate": "%s",
                                  "handoffOwnerUserId": %d,
                                  "candidateWelcomeMessage": "Welcome aboard Alice!",
                                  "summaryNotes": "SECRET_STAFF_ONBOARDING_NOTE"
                                }
                                """.formatted(today.plusDays(21), recruiterAUser.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summaryNotes").value("SECRET_STAFF_ONBOARDING_NOTE"));

        // Candidate sees onboarding without staff-only tasks or internal summaryNotes
        String candidateOnbJson = mockMvc.perform(get("/api/v1/candidate/onboarding")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        assertFalse(candidateOnbJson.contains("SECRET_STAFF_ONBOARDING_NOTE"));
        assertFalse(candidateOnbJson.contains("Workstation & Access Provisioning Request"));

        // Candidate can complete their candidate-owned task, but NOT a staff-owned task
        Long candidateTaskId = null;
        Long staffTaskId = null;
        for (JsonNode task : handoffNode.path("tasks")) {
            if ("Candidate".equalsIgnoreCase(task.path("ownerLabel").asText())) {
                candidateTaskId = task.path("id").asLong();
            } else {
                staffTaskId = task.path("id").asLong();
            }
        }
        assertTrue(candidateTaskId != null && staffTaskId != null);

        mockMvc.perform(patch("/api/v1/candidate/onboarding/{handoffId}/tasks/{taskId}", handoffId, staffTaskId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/candidate/onboarding/{handoffId}/tasks/{taskId}", handoffId, candidateTaskId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));
    }

    @Test
    void offerDeclineWithdrawAndAutoExpirationWork() throws Exception {
        Application appB = createApplication(recruiterAJob, candidateB, "INTERVIEW");
        LocalDate today = LocalDate.now();

        // Create and send offer immediately
        MvcResult sentRes = mockMvc.perform(post("/api/v1/manage/offers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "applicationId": %d,
                                  "jobTitle": "Senior Backend Engineer",
                                  "compensationAmount": 120000,
                                  "compensationCurrency": "USD",
                                  "compensationFrequency": "ANNUAL",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "REMOTE",
                                  "startDate": "%s",
                                  "expirationDate": "%s",
                                  "sendImmediately": true
                                }
                                """.formatted(appB.getId(), today.plusDays(15), today.plusDays(5))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("SENT"))
                .andReturn();
        Long offer1Id = objectMapper.readTree(sentRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Candidate B declines offer -> recruiter notified, onboarding not created
        mockMvc.perform(post("/api/v1/candidate/offers/{offerId}/decline", offer1Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateBToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"note":"Accepted another role"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DECLINED"));

        assertTrue(onboardingHandoffRepository.findByOfferId(offer1Id).isEmpty());
        assertTrue(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(recruiterAUser.getId())
                .stream().anyMatch(n -> n.getType() == NotificationType.OFFER_DECLINED));

        // Recruiter issues revised offer and withdraws it
        MvcResult offer2Res = mockMvc.perform(post("/api/v1/manage/offers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "applicationId": %d,
                                  "jobTitle": "Senior Backend Engineer",
                                  "compensationAmount": 135000,
                                  "compensationCurrency": "USD",
                                  "compensationFrequency": "ANNUAL",
                                  "employmentType": "FULL_TIME",
                                  "workMode": "REMOTE",
                                  "startDate": "%s",
                                  "expirationDate": "%s",
                                  "sendImmediately": true
                                }
                                """.formatted(appB.getId(), today.plusDays(15), today.plusDays(5))))
                .andExpect(status().isCreated())
                .andReturn();
        Long offer2Id = objectMapper.readTree(offer2Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/manage/offers/{offerId}/withdraw", offer2Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(recruiterAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"note":"Role put on hold"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("WITHDRAWN"));

        // Overdue SENT offer auto-expires on read and notifies candidate & recruiter
        Offer overdueOffer = new Offer();
        overdueOffer.setApplication(appB);
        overdueOffer.setCreatedByUser(recruiterAUser);
        overdueOffer.setUpdatedByUser(recruiterAUser);
        overdueOffer.setJobTitle("Overdue Offer");
        overdueOffer.setCompensationAmount(new BigDecimal("110000"));
        overdueOffer.setCompensationCurrency("USD");
        overdueOffer.setEmploymentType(EmploymentType.FULL_TIME);
        overdueOffer.setWorkMode(WorkMode.REMOTE);
        overdueOffer.setStartDate(today.plusDays(10));
        overdueOffer.setExpirationDate(today.minusDays(1));
        overdueOffer.setStatus(OfferStatus.SENT);
        overdueOffer = offerRepository.save(overdueOffer);

        mockMvc.perform(get("/api/v1/candidate/offers/{offerId}", overdueOffer.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidateBToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EXPIRED"));

        assertTrue(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(recruiterAUser.getId())
                .stream().anyMatch(n -> n.getType() == NotificationType.OFFER_EXPIRED));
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
        r.setJobTitle("Lead Recruiter");
        return recruiterRepository.save(r);
    }

    private Candidate saveCandidate(User user) {
        Candidate c = new Candidate();
        c.setUser(user);
        c.setYearsOfExperience(4);
        return candidateRepository.save(c);
    }

    private Application createApplication(Job job, Candidate candidate, String stage) {
        Application app = new Application();
        app.setJob(job);
        app.setCandidate(candidate);
        app.setStatus(stage);
        app.setMatchPercentage(new BigDecimal("85.00"));
        Application saved = applicationRepository.save(app);

        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.setApplication(saved);
        history.setFromStatus(null);
        history.setToStatus(stage);
        history.setChangedByUser(candidate.getUser());
        applicationHistoryRepository.save(history);
        return saved;
    }

    private void advanceToStage(Application app, String stage) {
        String prev = app.getStatus();
        app.setStatus(stage);
        applicationRepository.save(app);
        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.setApplication(app);
        history.setFromStatus(prev);
        history.setToStatus(stage);
        history.setChangedByUser(recruiterAUser);
        applicationHistoryRepository.save(history);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
