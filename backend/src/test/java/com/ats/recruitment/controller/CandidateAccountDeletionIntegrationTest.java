package com.ats.recruitment.controller;

import com.ats.recruitment.entity.AccountDeletionRequest;
import com.ats.recruitment.entity.AccountDeletionStatus;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Notification;
import com.ats.recruitment.entity.NotificationType;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Resume;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.SavedJob;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.AccountDeletionRequestRepository;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.ResumeRepository;
import com.ats.recruitment.repository.SavedJobRepository;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CandidateAccountDeletionIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private ResumeRepository resumeRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private SavedJobRepository savedJobRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AccountDeletionRequestRepository deletionRequestRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @MockitoBean private EmailService emailService;

    private User candidateUser;
    private User otherCandidateUser;
    private User recruiterUser;
    private Candidate candidate;
    private Job job;
    private Path tempResumeFile;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = String.valueOf(System.nanoTime());

        Company company = new Company();
        company.setName("Acme Corp " + suffix);
        company = companyRepository.save(company);

        recruiterUser = new User();
        recruiterUser.setFullName("Recruiter");
        recruiterUser.setEmail("rec." + suffix + "@acme.test");
        recruiterUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        recruiterUser.setRole(Role.RECRUITER);
        recruiterUser.setActive(true);
        recruiterUser = userRepository.save(recruiterUser);

        Recruiter recruiter = new Recruiter();
        recruiter.setUser(recruiterUser);
        recruiter.setCompany(company);
        recruiter = recruiterRepository.save(recruiter);

        job = new Job();
        job.setCompany(company);
        job.setRecruiter(recruiter);
        job.setTitle("Staff Engineer " + suffix);
        job.setDescription("Build systems");
        job.setLocation("Bengaluru");
        job.setStatus(JobStatus.OPEN);
        job = jobRepository.save(job);

        candidateUser = new User();
        candidateUser.setFullName("Asha Candidate");
        candidateUser.setEmail("asha." + suffix + "@mail.test");
        candidateUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        candidateUser.setRole(Role.CANDIDATE);
        candidateUser.setActive(true);
        candidateUser = userRepository.save(candidateUser);

        candidate = new Candidate();
        candidate.setUser(candidateUser);
        candidate.setPhone("9876543210");
        candidate.setLocation("Pune");
        candidate.setHeadline("Java Developer");
        candidate.setYearsOfExperience(4);
        candidate = candidateRepository.save(candidate);

        otherCandidateUser = new User();
        otherCandidateUser.setFullName("Other Candidate");
        otherCandidateUser.setEmail("other." + suffix + "@mail.test");
        otherCandidateUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        otherCandidateUser.setRole(Role.CANDIDATE);
        otherCandidateUser.setActive(true);
        otherCandidateUser = userRepository.save(otherCandidateUser);

        tempResumeFile = Files.createTempFile("ats-del-resume-", ".pdf");
        Files.writeString(tempResumeFile, "%PDF-1.4 sample");

        Resume resume = new Resume();
        resume.setCandidate(candidate);
        resume.setFileName("asha.pdf");
        resume.setContentType("application/pdf");
        resume.setFileSize(15L);
        resume.setStoredFilePath(tempResumeFile.toAbsolutePath().toString());
        resume = resumeRepository.save(resume);

        Application app = new Application();
        app.setJob(job);
        app.setCandidate(candidate);
        app.setResume(resume);
        app.setStatus("APPLIED");
        app.setCoverLetter("Personal cover letter");
        applicationRepository.save(app);

        SavedJob savedJob = new SavedJob();
        savedJob.setCandidate(candidate);
        savedJob.setJob(job);
        savedJobRepository.save(savedJob);

        Notification notif = new Notification();
        notif.setUser(candidateUser);
        notif.setType(NotificationType.APPLICATION_STATUS);
        notif.setTitle("Test");
        notif.setMessage("Message");
        notificationRepository.save(notif);

        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(EmailService.EmailDeliveryResult.deliveredResult());
    }

    @Test
    void nonCandidateBlockedAndFullDeletionFlowWorksSafely() throws Exception {
        String candToken = jwtService.generateToken(candidateUser);
        String recToken = jwtService.generateToken(recruiterUser);
        String originalEmail = candidateUser.getEmail();

        // Non-candidate blocked
        mockMvc.perform(get("/api/v1/candidate/profile/delete-account")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isForbidden());

        // Wrong password rejected
        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"WrongPass!\",\"confirmationText\":\"DELETE\"}"))
                .andExpect(status().isBadRequest());

        // Mail failure prevents deletion initiation
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(false, false, "SMTP_SEND_FAILED", "SMTP error"));
        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Password123!\",\"confirmationText\":\"DELETE\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("We couldn't send your confirmation code. Please try again later."));

        // Valid request sends email -> reports ACCEPTED_BY_PROVIDER (not DELIVERED)
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(EmailService.EmailDeliveryResult.deliveredResult());
        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Password123!\",\"confirmationText\":\"DELETE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPending").value(true))
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("ACCEPTED_BY_PROVIDER"))
                .andExpect(jsonPath("$.data.emailDiagnostics.recipient").value(originalEmail));

        ArgumentCaptor<EmailContent> captor1 = ArgumentCaptor.forClass(EmailContent.class);
        verify(emailService, atLeastOnce()).sendEmailWithOutcome(eq(originalEmail), captor1.capture(), anyString());
        Matcher m1 = Pattern.compile(">(\\d{6})<").matcher(captor1.getValue().htmlBody());
        assertThat(m1.find()).isTrue();
        String code1 = m1.group(1);

        // Resend generates a fresh code and invalidates code1
        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/resend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("ACCEPTED_BY_PROVIDER"));

        ArgumentCaptor<EmailContent> captor2 = ArgumentCaptor.forClass(EmailContent.class);
        verify(emailService, atLeastOnce()).sendEmailWithOutcome(eq(originalEmail), captor2.capture(), anyString());
        Matcher m2 = Pattern.compile(">(\\d{6})<").matcher(captor2.getValue().htmlBody());
        assertThat(m2.find()).isTrue();
        String code = m2.group(1);

        if (!code1.equals(code)) {
            mockMvc.perform(post("/api/v1/candidate/profile/delete-account/confirm")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\":\"" + code1 + "\"}"))
                    .andExpect(status().isBadRequest());
        }

        // Wrong code rejected without deleting
        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"000000\"}"))
                .andExpect(status().isBadRequest());
        assertThat(userRepository.findById(candidateUser.getId()).orElseThrow().isActive()).isTrue();

        // Confirm deletion succeeds
        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk());

        // User anonymized & deactivated, files/saved/notifications deleted, job & other candidate preserved
        User deletedUser = userRepository.findById(candidateUser.getId()).orElseThrow();
        assertThat(deletedUser.isActive()).isFalse();
        assertThat(deletedUser.getEmail()).isNotEqualTo(originalEmail);
        assertThat(deletedUser.getFullName()).isEqualTo("Deleted Candidate");
        assertThat(Files.exists(tempResumeFile)).isFalse();
        assertThat(resumeRepository.findAllByCandidateIdOrderByUploadedAtDesc(candidate.getId())).isEmpty();
        assertThat(savedJobRepository.findAllByCandidateIdOrderByCreatedAtDesc(candidate.getId())).isEmpty();
        assertThat(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(candidateUser.getId())).isEmpty();
        assertThat(jobRepository.findById(job.getId())).isPresent();
        assertThat(userRepository.findById(otherCandidateUser.getId()).orElseThrow().isActive()).isTrue();

        // Existing token is immediately rejected
        mockMvc.perform(get("/api/v1/candidate/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isUnauthorized());

        // Login with old email rejected
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + originalEmail + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredCodeAndRateLimitAreEnforcedWithoutDeletingOtherAccount() throws Exception {
        String otherToken = jwtService.generateToken(otherCandidateUser);

        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Password123!\",\"confirmationText\":\"DELETE\"}"))
                .andExpect(status().isOk());

        AccountDeletionRequest pending = deletionRequestRepository
                .findFirstByUserIdAndStatusOrderByCreatedAtDesc(otherCandidateUser.getId(), AccountDeletionStatus.PENDING)
                .orElseThrow();
        pending.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        deletionRequestRepository.save(pending);

        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/confirm")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"123456\"}"))
                .andExpect(status().isBadRequest());
        assertThat(userRepository.findById(otherCandidateUser.getId()).orElseThrow().isActive()).isTrue();

        // Request 5 times -> 6th hits 429 rate limit
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/v1/candidate/profile/delete-account/request")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"Password123!\",\"confirmationText\":\"DELETE\"}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/resend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isTooManyRequests());
    }
}
