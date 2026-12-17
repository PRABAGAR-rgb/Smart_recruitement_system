package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
import com.ats.recruitment.service.EmailService;
import com.ats.recruitment.service.EmailTemplateService.EmailContent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecruiterStatusNotificationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @MockitoBean private EmailService emailService;

    private User recruiterUser;
    private User candidateUser;
    private Company company;
    private Application application;

    @BeforeEach
        @SuppressWarnings("unused")
    void setUp() {
        String suffix = String.valueOf(System.nanoTime());

        Company newCompany = new Company();
        newCompany.setName("Acme Hiring " + suffix);
        this.company = companyRepository.save(newCompany);

        recruiterUser = new User();
        recruiterUser.setFullName("Recruiter One");
        recruiterUser.setEmail("rec." + suffix + "@acme.test");
        recruiterUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        recruiterUser.setRole(Role.RECRUITER);
        recruiterUser.setActive(true);
        recruiterUser = userRepository.save(recruiterUser);

        Recruiter recruiter = new Recruiter();
        recruiter.setUser(recruiterUser);
        recruiter.setCompany(company);
        recruiter = recruiterRepository.save(recruiter);

        candidateUser = new User();
        candidateUser.setFullName("Candidate One");
        candidateUser.setEmail("cand." + suffix + "@mail.test");
        candidateUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        candidateUser.setRole(Role.CANDIDATE);
        candidateUser.setActive(true);
        candidateUser = userRepository.save(candidateUser);

        Candidate candidate = new Candidate();
        candidate.setUser(candidateUser);
        candidate.setYearsOfExperience(4);
        candidate = candidateRepository.save(candidate);

        Job job = new Job();
        job.setCompany(this.company);
        job.setRecruiter(recruiter);
        job.setTitle("Backend Platform Engineer");
        job.setDescription("Build APIs");
        job.setLocation("Bengaluru");
        job.setStatus(JobStatus.OPEN);
        job = jobRepository.save(job);

        application = new Application();
        application.setJob(job);
        application.setCandidate(candidate);
        application.setStatus("APPLIED");
        application = applicationRepository.save(application);

        when(emailService.getFrontendBaseUrl()).thenReturn("http://localhost:5173");
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(EmailService.EmailDeliveryResult.deliveredResult());
    }

    @Test
    void allCandidateFacingStatusesSendInAppAndSafeEmailWithoutPrivateNotes() throws Exception {
        String recToken = jwtService.generateToken(recruiterUser);
        String[][] cases = {
                {"SCREENING", "Under Review"},
                {"SHORTLISTED", "Shortlisted"},
                {"INTERVIEW", "Interview"},
                {"OFFER", "Offer"},
                {"HIRED", "Hired"},
                {"REJECTED", "Rejected"},
                {"APPLIED", "Submitted"}
        };

                for (String[] testCase : cases) {
                        String stage = testCase[0];
            mockMvc.perform(patch("/api/v1/manage/applications/" + application.getId() + "/stage")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"stage\":\"" + stage + "\",\"internalNote\":\"CONFIDENTIAL_NOTE_" + stage + "\",\"notifyCandidate\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value(stage))
                    .andExpect(jsonPath("$.data.emailNotificationStatus").value("ACCEPTED_BY_PROVIDER"))
                    .andExpect(jsonPath("$.data.emailNotificationMessage").value(org.hamcrest.Matchers.containsString("Accepted by mail provider")))
                    .andExpect(jsonPath("$.data.emailNotificationMessage").value(org.hamcrest.Matchers.containsString("Final inbox delivery can take time")))
                    .andExpect(jsonPath("$.data.emailDiagnostics.recipient").value(candidateUser.getEmail()));
        }

        assertThat(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(candidateUser.getId()))
                .hasSize(cases.length);

        ArgumentCaptor<EmailContent> captor = ArgumentCaptor.forClass(EmailContent.class);
        verify(emailService, times(cases.length))
                .sendEmailWithOutcome(eq(candidateUser.getEmail()), captor.capture(), anyString());

        var sentEmails = captor.getAllValues();
                var sentEmailIterator = sentEmails.iterator();
                for (String[] testCase : cases) {
                        String expectedLabel = testCase[1];
                        EmailContent email = sentEmailIterator.next();
            assertThat(email.subject()).startsWith("TalentPulse ATS | Your Backend Platform Engineer application ");
            assertThat(email.htmlBody()).contains(candidateUser.getFullName());
            assertThat(email.htmlBody()).contains("Backend Platform Engineer");
            assertThat(email.htmlBody()).contains(company.getName());
            assertThat(email.htmlBody()).contains(expectedLabel);
            assertThat(email.htmlBody()).doesNotContain("CONFIDENTIAL_NOTE_");
        }
    }

    @Test
    void mailFailurePreservesSavedStatusAndInAppNotificationAndAllowsSafeRetry() throws Exception {
        String recToken = jwtService.generateToken(recruiterUser);
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(false, false, "SMTP_SEND_FAILED", "SMTP refused"));

        mockMvc.perform(patch("/api/v1/manage/applications/" + application.getId() + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stage\":\"REJECTED\",\"notifyCandidate\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("FAILED"));

        assertThat(applicationRepository.findById(application.getId()).orElseThrow().getStatus())
                .isEqualTo("REJECTED");
        assertThat(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(candidateUser.getId()))
                .hasSize(1);

        // Retry after fixing SMTP uses identical dedupe key and succeeds without duplicating in-app notification
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(EmailService.EmailDeliveryResult.deliveredResult());

        mockMvc.perform(post("/api/v1/manage/applications/" + application.getId() + "/retry-status-email")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("ACCEPTED_BY_PROVIDER"));

        ArgumentCaptor<String> dedupeCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, times(2)).sendEmailWithOutcome(eq(candidateUser.getEmail()), any(), dedupeCaptor.capture());
        assertThat(dedupeCaptor.getAllValues().get(0)).isEqualTo(dedupeCaptor.getAllValues().get(1));

        assertThat(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(candidateUser.getId()))
                .hasSize(1);
    }

    @Test
    void notifyCandidateFalseSkipsEmailAndInAppNotification() throws Exception {
        String recToken = jwtService.generateToken(recruiterUser);

        mockMvc.perform(patch("/api/v1/manage/applications/" + application.getId() + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stage\":\"SCREENING\",\"notifyCandidate\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SCREENING"))
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("NOT_REQUESTED"));

        assertThat(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(candidateUser.getId()))
                .isEmpty();
        verify(emailService, never()).sendEmailWithOutcome(anyString(), any(), anyString());
    }

    @Test
    void retryStatusEmailEnforcesRateLimit() throws Exception {
        String recToken = jwtService.generateToken(recruiterUser);
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(false, false, "SMTP_SEND_FAILED", "SMTP refused"));

        mockMvc.perform(patch("/api/v1/manage/applications/" + application.getId() + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stage\":\"REJECTED\",\"notifyCandidate\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("FAILED"));

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/manage/applications/" + application.getId() + "/retry-status-email")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.emailNotificationStatus").value("FAILED"));
        }

        mockMvc.perform(post("/api/v1/manage/applications/" + application.getId() + "/retry-status-email")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void updatingOneOfTwoCandidatesOnSameJobNotifiesOnlyTargetCandidate() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        User secondUser = new User();
        secondUser.setFullName("Other Applicant");
        secondUser.setEmail("other.cand." + suffix + "@mail.test");
        secondUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        secondUser.setRole(Role.CANDIDATE);
        secondUser.setActive(true);
        secondUser = userRepository.save(secondUser);

        Candidate secondCandidate = new Candidate();
        secondCandidate.setUser(secondUser);
        secondCandidate = candidateRepository.save(secondCandidate);

        Application secondApplication = new Application();
        secondApplication.setJob(application.getJob());
        secondApplication.setCandidate(secondCandidate);
        secondApplication.setStatus("APPLIED");
        secondApplication = applicationRepository.save(secondApplication);

        String recToken = jwtService.generateToken(recruiterUser);
        mockMvc.perform(patch("/api/v1/manage/applications/" + application.getId() + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stage\":\"SHORTLISTED\",\"notifyCandidate\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SHORTLISTED"))
                .andExpect(jsonPath("$.data.emailDiagnostics.recipient").value(candidateUser.getEmail()));

        verify(emailService, times(1)).sendEmailWithOutcome(eq(candidateUser.getEmail()), any(), anyString());
        verify(emailService, never()).sendEmailWithOutcome(eq(secondUser.getEmail()), any(), anyString());
        assertThat(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(candidateUser.getId())).hasSize(1);
        assertThat(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(secondUser.getId())).isEmpty();
        assertThat(applicationRepository.findById(secondApplication.getId()).orElseThrow().getStatus()).isEqualTo("APPLIED");
    }
}
