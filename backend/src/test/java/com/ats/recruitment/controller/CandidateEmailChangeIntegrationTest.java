package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.EmailChangeRequest;
import com.ats.recruitment.entity.EmailChangeStatus;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.EmailChangeRequestRepository;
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
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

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
class CandidateEmailChangeIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private EmailChangeRequestRepository emailChangeRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @MockitoBean private EmailService emailService;

    private User candidateUser;
    private User otherUser;
    private User recruiterUser;
    private String oldEmail;
    private String newEmail;
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    @SuppressWarnings("unused")
    void setUp() {
        String suffix = String.valueOf(System.nanoTime());
        oldEmail = "cand.old." + suffix + "@mail.test";
        newEmail = "cand.new." + suffix + "@mail.test";

        candidateUser = createUser("Candidate One", oldEmail, Role.CANDIDATE);
        Candidate c = new Candidate();
        c.setUser(candidateUser);
        c.setYearsOfExperience(3);
        candidateRepository.save(c);

        otherUser = createUser("Other User", "other." + suffix + "@mail.test", Role.CANDIDATE);
        recruiterUser = createUser("Recruiter User", "rec." + suffix + "@corp.test", Role.RECRUITER);
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(EmailService.EmailDeliveryResult.deliveredResult());
    }

    @Test
    void candidateCanRequestResendCancelAndVerifyEmailChangeWithSecurityChecks() throws Exception {
        String candToken = jwtService.generateToken(candidateUser);
        String recToken = jwtService.generateToken(recruiterUser);

        // Non-candidate blocked
        mockMvc.perform(get("/api/v1/candidate/profile/email-change")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isForbidden());

        // Same email rejected
        mockMvc.perform(post("/api/v1/candidate/profile/email-change/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newEmail\":\"" + oldEmail + "\"}"))
                .andExpect(status().isBadRequest());

        // Duplicate email used by another account rejected
        mockMvc.perform(post("/api/v1/candidate/profile/email-change/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newEmail\":\"" + otherUser.getEmail() + "\"}"))
                .andExpect(status().isConflict());

        // Request valid email change -> PENDING, old email still active
        mockMvc.perform(post("/api/v1/candidate/profile/email-change/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newEmail\":\"" + newEmail + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPending").value(true))
                .andExpect(jsonPath("$.data.currentEmail").value(oldEmail))
                .andExpect(jsonPath("$.data.pendingNewEmail").value(newEmail));

        assertThat(userRepository.findById(candidateUser.getId()).orElseThrow().getEmail()).isEqualTo(oldEmail);

        // Cancel pending change
        mockMvc.perform(post("/api/v1/candidate/profile/email-change/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPending").value(false));

        // Request again & resend
        mockMvc.perform(post("/api/v1/candidate/profile/email-change/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newEmail\":\"" + newEmail + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/candidate/profile/email-change/resend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPending").value(true));

        ArgumentCaptor<EmailContent> contentCaptor = ArgumentCaptor.forClass(EmailContent.class);
        verify(emailService, atLeastOnce()).sendEmailWithOutcome(eq(newEmail), contentCaptor.capture(), anyString());
        String html = contentCaptor.getValue().htmlBody();
        Matcher m = Pattern.compile(">(\\d{6})<").matcher(html);
        assertThat(m.find()).isTrue();
        String validCode = m.group(1);

        // Wrong code rejected
        mockMvc.perform(post("/api/v1/candidate/profile/email-change/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"000000\"}"))
                .andExpect(status().isBadRequest());

        // Valid code updates email, issues new token, and notifies old email
        MvcResult verifyRes = mockMvc.perform(post("/api/v1/candidate/profile/email-change/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + validCode + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(newEmail))
                .andReturn();

        String refreshedToken = mapper.readTree(verifyRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asString();
        assertThat(refreshedToken).isNotBlank();

        verify(emailService, atLeastOnce()).sendEmailAsync(eq(oldEmail), org.mockito.ArgumentMatchers.any(), anyString());

        // Profile and login work with new email
        mockMvc.perform(get("/api/v1/candidate/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshedToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(newEmail));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + newEmail + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(newEmail));
    }

    @Test
    void expiredVerificationCodeIsRejected() throws Exception {
        String candToken = jwtService.generateToken(candidateUser);
        mockMvc.perform(post("/api/v1/candidate/profile/email-change/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newEmail\":\"" + newEmail + "\"}"))
                .andExpect(status().isOk());

        EmailChangeRequest pending = emailChangeRepository
                .findFirstByUserIdAndStatusOrderByCreatedAtDesc(candidateUser.getId(), EmailChangeStatus.PENDING)
                .orElseThrow();
        pending.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        emailChangeRepository.save(pending);

        mockMvc.perform(post("/api/v1/candidate/profile/email-change/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"123456\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mailDeliveryFailureReturnsServiceUnavailable() throws Exception {
        String candToken = jwtService.generateToken(candidateUser);
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(false, false, "SMTP_SEND_FAILED", "SMTP failed"));

        mockMvc.perform(post("/api/v1/candidate/profile/email-change/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newEmail\":\"" + newEmail + "\"}"))
                .andExpect(status().isServiceUnavailable());

        assertThat(userRepository.findById(candidateUser.getId()).orElseThrow().getEmail()).isEqualTo(oldEmail);
    }

    @Test
    void rateLimitRejectsExcessiveRequests() throws Exception {
        String candToken = jwtService.generateToken(candidateUser);
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/candidate/profile/email-change/request")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"newEmail\":\"" + newEmail + "\"}"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/candidate/profile/email-change/request")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newEmail\":\"" + newEmail + "\"}"))
                .andExpect(status().isTooManyRequests());
    }

    private User createUser(String name, String email, Role role) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Password123!"));
        u.setRole(role);
        u.setActive(true);
        return userRepository.save(u);
    }
}
