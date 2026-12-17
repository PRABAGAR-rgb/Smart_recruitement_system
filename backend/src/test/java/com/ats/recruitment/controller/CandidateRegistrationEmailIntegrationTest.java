package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.service.EmailService;
import com.ats.recruitment.service.EmailTemplateService.EmailContent;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CandidateRegistrationEmailIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private EmailService emailService;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void candidateRegistrationSendsWelcomeEmailWithoutPassword() throws Exception {
        String email = "welcome." + System.nanoTime() + "@mail.test";
        when(emailService.getFrontendBaseUrl()).thenReturn("http://localhost:5173");
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(EmailService.EmailDeliveryResult.deliveredResult());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Asha Candidate\",\"email\":\"" + email + "\",\"password\":\"SecretPass123!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("SMTP_ACCEPTED"))
                .andExpect(jsonPath("$.data.user.email").value(email));

        ArgumentCaptor<EmailContent> captor = ArgumentCaptor.forClass(EmailContent.class);
        verify(emailService, times(1)).sendEmailWithOutcome(eq(email), captor.capture(), anyString());

        EmailContent sent = captor.getValue();
        assertThat(sent.subject()).contains("Welcome to TalentPulse ATS");
        assertThat(sent.htmlBody()).contains(email);
        assertThat(sent.htmlBody()).doesNotContain("SecretPass123!");
    }

    @Test
    void mailFailureDuringRegistrationStillCreatesAccountAndAllowsRetry() throws Exception {
        String email = "welcome.fail." + System.nanoTime() + "@mail.test";
        when(emailService.getFrontendBaseUrl()).thenReturn("http://localhost:5173");
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(false, false, "SMTP_AUTH_FAILED", "Auth failed"));

        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Riya Candidate\",\"email\":\"" + email + "\",\"password\":\"SecretPass123!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("FAILED"))
                .andReturn();

        assertThat(userRepository.existsByEmailIgnoreCase(email)).isTrue();
        String token = mapper.readTree(regResult.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(EmailService.EmailDeliveryResult.deliveredResult());

        mockMvc.perform(post("/api/v1/auth/resend-welcome-email")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SMTP_ACCEPTED"));
    }

    @Test
    void candidateLoginSendsNotificationWithoutSecretsAndNonCandidateSkipsIt() throws Exception {
        String candEmail = "login.cand." + System.nanoTime() + "@mail.test";
        User cand = new User();
        cand.setFullName("Login Candidate");
        cand.setEmail(candEmail);
        cand.setPasswordHash(passwordEncoder.encode("SecretPass123!"));
        cand.setRole(Role.CANDIDATE);
        cand.setActive(true);
        userRepository.save(cand);

        String recEmail = "login.rec." + System.nanoTime() + "@corp.test";
        User rec = new User();
        rec.setFullName("Login Recruiter");
        rec.setEmail(recEmail);
        rec.setPasswordHash(passwordEncoder.encode("SecretPass123!"));
        rec.setRole(Role.RECRUITER);
        rec.setActive(true);
        userRepository.save(rec);

        when(emailService.getFrontendBaseUrl()).thenReturn("http://localhost:5173");
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(EmailService.EmailDeliveryResult.deliveredResult());

        // Failed login sends no email
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + candEmail + "\",\"password\":\"WrongPass!\"}"))
                .andExpect(status().isUnauthorized());
        verify(emailService, never()).sendEmailWithOutcome(eq(candEmail), any(), anyString());

        // Successful candidate login sends notification without password or token
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + candEmail + "\",\"password\":\"SecretPass123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("SMTP_ACCEPTED"))
                .andReturn();

        String token = mapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        ArgumentCaptor<EmailContent> captor = ArgumentCaptor.forClass(EmailContent.class);
        verify(emailService, times(1)).sendEmailWithOutcome(eq(candEmail), captor.capture(), anyString());
        EmailContent sent = captor.getValue();
        assertThat(sent.subject()).contains("New sign-in to your TalentPulse ATS account");
        assertThat(sent.htmlBody()).contains("IST");
        assertThat(sent.htmlBody()).doesNotContain("SecretPass123!");
        assertThat(sent.htmlBody()).doesNotContain(token);

        // Recruiter login does not send candidate login email
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + recEmail + "\",\"password\":\"SecretPass123!\"}"))
                .andExpect(status().isOk());
        verify(emailService, never()).sendEmailWithOutcome(eq(recEmail), any(), anyString());
    }

    @Test
    void mailFailureDuringCandidateLoginStillSucceedsAndAllowsRetry() throws Exception {
        String candEmail = "login.fail." + System.nanoTime() + "@mail.test";
        User cand = new User();
        cand.setFullName("Fail Candidate");
        cand.setEmail(candEmail);
        cand.setPasswordHash(passwordEncoder.encode("SecretPass123!"));
        cand.setRole(Role.CANDIDATE);
        cand.setActive(true);
        userRepository.save(cand);

        when(emailService.getFrontendBaseUrl()).thenReturn("http://localhost:5173");
        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(new EmailService.EmailDeliveryResult(false, false, "SMTP_SEND_FAILED", "SMTP error"));

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + candEmail + "\",\"password\":\"SecretPass123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailNotificationStatus").value("FAILED"))
                .andReturn();

        String token = mapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        when(emailService.sendEmailWithOutcome(anyString(), any(), anyString()))
                .thenReturn(EmailService.EmailDeliveryResult.deliveredResult());

        mockMvc.perform(post("/api/v1/auth/resend-login-email")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SMTP_ACCEPTED"));
    }
}
