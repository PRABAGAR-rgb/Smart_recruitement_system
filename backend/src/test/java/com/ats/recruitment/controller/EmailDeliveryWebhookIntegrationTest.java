package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.EmailDeliveryEvent;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.EmailDeliveryEventRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.NotificationRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
import com.ats.recruitment.service.EmailDeliveryState;
import com.ats.recruitment.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.mail.webhook-secret=whsec_dGVzdC13ZWJob29rLXNlY3JldC0zMmJ5dGVz",
        "app.mail.webhook-tolerance-seconds=300"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmailDeliveryWebhookIntegrationTest {

    private static final String RAW_SECRET_B64 = "dGVzdC13ZWJob29rLXNlY3JldC0zMmJ5dGVz";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private ApplicationRepository applicationRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private EmailDeliveryEventRepository eventRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @MockitoBean private EmailService emailService;

    private User recruiterUser;
    private User candidateUser;
    private Application application;

    @BeforeEach
    void setUp() {
        String suffix = String.valueOf(System.nanoTime());

        Company company = new Company();
        company.setName("Webhook Test Corp " + suffix);
        company = companyRepository.save(company);

        recruiterUser = new User();
        recruiterUser.setFullName("Recruiter Webhook");
        recruiterUser.setEmail("rec.wh." + suffix + "@corp.test");
        recruiterUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        recruiterUser.setRole(Role.RECRUITER);
        recruiterUser.setActive(true);
        recruiterUser = userRepository.save(recruiterUser);

        Recruiter recruiter = new Recruiter();
        recruiter.setUser(recruiterUser);
        recruiter.setCompany(company);
        recruiter = recruiterRepository.save(recruiter);

        candidateUser = new User();
        candidateUser.setFullName("Candidate Mailbox");
        candidateUser.setEmail("cand.wh." + suffix + "@mail.test");
        candidateUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        candidateUser.setRole(Role.CANDIDATE);
        candidateUser.setActive(true);
        candidateUser = userRepository.save(candidateUser);

        Candidate candidate = new Candidate();
        candidate.setUser(candidateUser);
        candidate.setYearsOfExperience(3);
        candidate = candidateRepository.save(candidate);

        Job job = new Job();
        job.setCompany(company);
        job.setRecruiter(recruiter);
        job.setTitle("Reliability Engineer " + suffix);
        job.setDescription("Monitor delivery");
        job.setLocation("Bengaluru");
        job.setStatus(JobStatus.OPEN);
        job = jobRepository.save(job);

        application = new Application();
        application.setJob(job);
        application.setCandidate(candidate);
        application.setStatus("APPLIED");
        application = applicationRepository.save(application);

        when(emailService.getFrontendBaseUrl()).thenReturn("http://localhost:5173");
        when(emailService.getProviderName()).thenReturn("resend");
    }

    @Test
    void webhookRejectsInvalidSignatureAndTracksAcceptedDeferredBouncedDeliveredAndSafeRetry() throws Exception {
        String recToken = jwtService.generateToken(recruiterUser);
        String msgId = "re_msg_" + System.nanoTime();

        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(
                        EmailDeliveryState.ACCEPTED_BY_PROVIDER,
                        true,
                        false,
                        "PROVIDER_ACCEPTED",
                        "Accepted by Resend",
                        candidateUser.getEmail(),
                        "api.resend.com",
                        msgId,
                        "HTTP 200 accepted"
                ));

        // 1. Update status -> ACCEPTED_BY_PROVIDER persisted (not falsely "DELIVERED")
        mockMvc.perform(patch("/api/v1/manage/applications/" + application.getId() + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stage\":\"SHORTLISTED\",\"notifyCandidate\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("ACCEPTED_BY_PROVIDER"))
                .andExpect(jsonPath("$.data.emailDiagnostics.recipient").value(candidateUser.getEmail()))
                .andExpect(jsonPath("$.data.emailDiagnostics.messageId").value(msgId));

        // 2. Retrying immediately while ACCEPTED_BY_PROVIDER suppresses duplicate without calling emailService again
        mockMvc.perform(post("/api/v1/manage/applications/" + application.getId() + "/retry-status-email")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("ACCEPTED_BY_PROVIDER"))
                .andExpect(jsonPath("$.data.emailDiagnostics.diagnosticCode").value("DEDUPLICATED"));
        verify(emailService, times(1)).sendEmailWithOutcome(eq(candidateUser.getEmail()), any(), anyString());

        // 3. Unsigned / bad signature webhook rejected
        String deferredBody = "{\"type\":\"email.delivery_delayed\",\"data\":{\"email_id\":\"" + msgId + "\",\"reason\":\"Mailbox full\"}}";
        mockMvc.perform(post("/api/v1/webhooks/email-events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deferredBody))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/webhooks/email-events")
                        .header("svix-id", "msg_1")
                        .header("svix-timestamp", String.valueOf(Instant.now().getEpochSecond()))
                        .header("svix-signature", "v1,invalidSignature==")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deferredBody))
                .andExpect(status().isUnauthorized());

        // 4. Valid Svix signature -> DEFERRED
        sendSignedSvixWebhook("msg_def_" + System.nanoTime(), deferredBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matched").value(true))
                .andExpect(jsonPath("$.data.status").value("DEFERRED"));

        mockMvc.perform(get("/api/v1/manage/applications/" + application.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("DEFERRED"));

        // 5. Valid Svix signature -> BOUNCED (does not expose candidate PII in webhook response)
        String bouncedBody = "{\"type\":\"email.bounced\",\"data\":{\"email_id\":\"" + msgId + "\",\"bounce\":{\"message\":\"550 5.1.1 User Unknown\"}}}";
        String webhookResponse = sendSignedSvixWebhook("msg_bnc_" + System.nanoTime(), bouncedBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("BOUNCED"))
                .andReturn().getResponse().getContentAsString();
        assertThat(webhookResponse).doesNotContain(candidateUser.getEmail());

        // 6. After BOUNCED, retry-status-email IS allowed and clears dedupe cleanly
        String retryMsgId = "re_retry_" + System.nanoTime();
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(
                        EmailDeliveryState.ACCEPTED_BY_PROVIDER,
                        true,
                        false,
                        "PROVIDER_ACCEPTED",
                        "Accepted by Resend",
                        candidateUser.getEmail(),
                        "api.resend.com",
                        retryMsgId,
                        "HTTP 200 accepted"
                ));

        mockMvc.perform(post("/api/v1/manage/applications/" + application.getId() + "/retry-status-email")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("ACCEPTED_BY_PROVIDER"))
                .andExpect(jsonPath("$.data.emailDiagnostics.messageId").value(retryMsgId));
        verify(emailService, times(2)).sendEmailWithOutcome(eq(candidateUser.getEmail()), any(), anyString());

        // 7. Valid Svix signature -> DELIVERED on retryMsgId
        String deliveredBody = "{\"type\":\"email.delivered\",\"data\":{\"email_id\":\"" + retryMsgId + "\"}}";
        sendSignedSvixWebhook("msg_del_" + System.nanoTime(), deliveredBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERED"));

        mockMvc.perform(get("/api/v1/manage/applications/" + application.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("DELIVERED"));

        EmailDeliveryEvent latest = eventRepository
                .findFirstByApplicationIdOrderByCreatedAtDesc(application.getId())
                .orElseThrow();
        assertThat(latest.getStatus()).isEqualTo(EmailDeliveryState.DELIVERED);
        assertThat(notificationRepository.findAllByUserIdOrderByCreatedAtDesc(candidateUser.getId())).hasSize(1);
    }

    @Test
    void candidateAccountDeletionEmailTracksDeferredBouncedResendAndDelivered() throws Exception {
        String candToken = jwtService.generateToken(candidateUser);
        String msgId1 = "re_del_req_" + System.nanoTime();
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(
                        EmailDeliveryState.ACCEPTED_BY_PROVIDER,
                        true,
                        false,
                        "PROVIDER_ACCEPTED",
                        "Accepted by Resend",
                        candidateUser.getEmail(),
                        "api.resend.com",
                        msgId1,
                        "HTTP 200 accepted"
                ));

        // 1. Request deletion -> ACCEPTED_BY_PROVIDER
        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Password123!\",\"confirmationText\":\"DELETE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPending").value(true))
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("ACCEPTED_BY_PROVIDER"))
                .andExpect(jsonPath("$.data.emailDiagnostics.recipient").value(candidateUser.getEmail()))
                .andExpect(jsonPath("$.data.emailDiagnostics.messageId").value(msgId1));

        // 2. Webhook -> DEFERRED
        String deferredBody = "{\"type\":\"email.delivery_delayed\",\"data\":{\"email_id\":\"" + msgId1 + "\",\"reason\":\"Temporary deferral\"}}";
        sendSignedSvixWebhook("msg_cd_def_" + System.nanoTime(), deferredBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matched").value(true))
                .andExpect(jsonPath("$.data.status").value("DEFERRED"));

        mockMvc.perform(get("/api/v1/candidate/profile/delete-account")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("DEFERRED"));

        // 3. Webhook -> BOUNCED
        String bouncedBody = "{\"type\":\"email.bounced\",\"data\":{\"email_id\":\"" + msgId1 + "\",\"bounce\":{\"message\":\"Mailbox unavailable\"}}}";
        sendSignedSvixWebhook("msg_cd_bnc_" + System.nanoTime(), bouncedBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("BOUNCED"));

        mockMvc.perform(get("/api/v1/candidate/profile/delete-account")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("BOUNCED"));

        // 4. Resend deletion code -> new ACCEPTED_BY_PROVIDER
        String msgId2 = "re_del_res_" + System.nanoTime();
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(
                        EmailDeliveryState.ACCEPTED_BY_PROVIDER,
                        true,
                        false,
                        "PROVIDER_ACCEPTED",
                        "Accepted by Resend",
                        candidateUser.getEmail(),
                        "api.resend.com",
                        msgId2,
                        "HTTP 200 accepted"
                ));

        mockMvc.perform(post("/api/v1/candidate/profile/delete-account/resend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("ACCEPTED_BY_PROVIDER"))
                .andExpect(jsonPath("$.data.emailDiagnostics.messageId").value(msgId2));

        // 5. Webhook -> DELIVERED
        String deliveredBody = "{\"type\":\"email.delivered\",\"data\":{\"email_id\":\"" + msgId2 + "\"}}";
        sendSignedSvixWebhook("msg_cd_dlv_" + System.nanoTime(), deliveredBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERED"));

        mockMvc.perform(get("/api/v1/candidate/profile/delete-account")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("DELIVERED"))
                .andExpect(jsonPath("$.data.hasPending").value(true));

        verify(emailService, times(2)).sendEmailWithOutcome(eq(candidateUser.getEmail()), any(), anyString());
        assertThat(userRepository.findById(candidateUser.getId())).isPresent();
    }

    private org.springframework.test.web.servlet.ResultActions sendSignedSvixWebhook(String svixId, String body) throws Exception {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        byte[] key = Base64.getDecoder().decode(RAW_SECRET_B64);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        String signed = ts == null ? "" : svixId + "." + ts + "." + body;
        String sig = "v1," + Base64.getEncoder().encodeToString(mac.doFinal(signed.getBytes(StandardCharsets.UTF_8)));

        return mockMvc.perform(post("/api/v1/webhooks/email-events")
                .header("svix-id", svixId)
                .header("svix-timestamp", ts)
                .header("svix-signature", sig)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
