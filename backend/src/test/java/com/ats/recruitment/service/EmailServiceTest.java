package com.ats.recruitment.service;

import com.ats.recruitment.config.MailProperties;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailServiceTest {

    @SuppressWarnings("unchecked")
    private ObjectProvider<JavaMailSender> providerOf(JavaMailSender sender) {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(sender);
        return provider;
    }

    @Test
    void dryRunModeLogsWithoutCallingMailSenderAndDeduplicatesRetries() {
        JavaMailSender sender = mock(JavaMailSender.class);
        MailProperties props = new MailProperties();
        props.setEnabled(false);

        EmailService emailService = new EmailService(providerOf(sender), props);
        EmailTemplateService templates = new EmailTemplateService();
        var content = templates.applicationConfirmation(
                "Asha", "Backend Engineer", "Acme Corp", "2026-12-09", "http://localhost:5173/candidate/applications"
        );

        assertThat(emailService.sendEmail("asha@example.test", content, "app-1")).isTrue();
        assertThat(emailService.sendEmail("asha@example.test", content, "app-1")).isFalse();
        verify(sender, Mockito.never()).send(any(MimeMessage.class));
    }

    @Test
    void enabledModeSendsMimeMessageAndHandlesMailProviderFailureGracefully() {
        JavaMailSender sender = mock(JavaMailSender.class);
        when(sender.createMimeMessage()).thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));

        MailProperties props = new MailProperties();
        props.setEnabled(true);
        props.setFrom("noreply@talentpulse.test");
        props.setFromName("TalentPulse ATS");

        EmailService emailService = new EmailService(providerOf(sender), props);
        EmailTemplateService templates = new EmailTemplateService();
        var invite = templates.teamInvitation(
                "Acme <Corp>", "Riya", "RECRUITER", "http://localhost:5173/accept-invitation?token=tok", "2026-12-16"
        );
        assertThat(invite.htmlBody()).contains("Acme &lt;Corp&gt;");

        assertThat(emailService.sendEmail("riya@example.test", invite, "inv-1")).isTrue();
        // Retrying the same key after success suppresses duplicate SMTP calls
        var deduped = emailService.sendEmailWithOutcome("riya@example.test", invite, "inv-1");
        assertThat(deduped.delivered()).isTrue();
        assertThat(deduped.diagnosticCode()).isEqualTo("DEDUPLICATED");
        verify(sender, times(1)).send(any(MimeMessage.class));

        // Failure on second key is caught and returns false without throwing; retrying after recovery sends once
        doThrow(new MailSendException("SMTP connection refused")).when(sender).send(any(MimeMessage.class));
        var failed = emailService.sendEmailWithOutcome("riya2@example.test", invite, "inv-2");
        assertThat(failed.delivered()).isFalse();
        assertThat(failed.diagnosticCode()).isEqualTo("SMTP_SEND_FAILED");

        Mockito.doNothing().when(sender).send(any(MimeMessage.class));
        var retried = emailService.sendEmailWithOutcome("riya2@example.test", invite, "inv-2");
        assertThat(retried.delivered()).isTrue();
        assertThat(retried.diagnosticCode()).isEqualTo("SMTP_ACCEPTED");
        verify(sender, times(3)).send(any(MimeMessage.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void resendProviderReturnsAcceptedWithMessageIdAndHandlesProviderHttpFailure() throws Exception {
        JavaMailSender sender = mock(JavaMailSender.class);
        HttpClient httpClient = mock(HttpClient.class);
        HttpResponse<String> okResp = mock(HttpResponse.class);
        when(okResp.statusCode()).thenReturn(200);
        when(okResp.body()).thenReturn("{\"id\":\"re_test_999\"}");

        HttpResponse<String> failResp = mock(HttpResponse.class);
        when(failResp.statusCode()).thenReturn(422);
        when(failResp.body()).thenReturn("{\"message\":\"Domain not verified\"}");

        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(okResp, failResp);

        MailProperties props = new MailProperties();
        props.setEnabled(true);
        props.setProvider("resend");
        props.setFrom("noreply@talentpulse.test");
        props.setFromName("TalentPulse ATS");
        props.setProviderApiKey("re_secret_api_key_value");

        EmailService emailService = new EmailService(providerOf(sender), props, httpClient);
        EmailTemplateService templates = new EmailTemplateService();
        var msg = templates.applicationStatusUpdated(
                "Asha", "Engineer", "Acme Corp", "Shortlisted", "Next steps", "http://localhost:5173/candidate/applications"
        );

        var accepted = emailService.sendEmailWithOutcome("asha@example.test", msg, "app-stat-1");
        assertThat(accepted.state()).isEqualTo(EmailDeliveryState.ACCEPTED_BY_PROVIDER);
        assertThat(accepted.messageId()).isEqualTo("re_test_999");
        assertThat(accepted.providerHost()).isEqualTo("api.resend.com");

        var rejected = emailService.sendEmailWithOutcome("asha@example.test", msg, "app-stat-2");
        assertThat(rejected.state()).isEqualTo(EmailDeliveryState.FAILED);
        assertThat(rejected.diagnosticCode()).isEqualTo("PROVIDER_HTTP_422");
        assertThat(rejected.message()).doesNotContain("re_secret_api_key_value");
    }

    @Test
    void resendProviderRejectsPersonalGmailSenderWithoutSpoofing() throws Exception {
        JavaMailSender sender = mock(JavaMailSender.class);
        HttpClient httpClient = mock(HttpClient.class);

        MailProperties props = new MailProperties();
        props.setEnabled(true);
        props.setProvider("resend");
        props.setFrom("candidate@gmail.com");
        props.setFromName("TalentPulse ATS");
        props.setProviderApiKey("re_secret_api_key_value");

        EmailService emailService = new EmailService(providerOf(sender), props, httpClient);
        EmailTemplateService templates = new EmailTemplateService();
        var msg = templates.candidateLoginNotification("Asha", "asha@example.test", "11-12-2026 01:00 AM IST", "http://localhost:5173/candidate");

        var result = emailService.sendEmailWithOutcome("asha@example.test", msg, "login-1");
        assertThat(result.state()).isEqualTo(EmailDeliveryState.FAILED);
        assertThat(result.diagnosticCode()).isEqualTo("INVALID_SENDER_DOMAIN");
        verify(httpClient, Mockito.never()).send(any(HttpRequest.class), any());
    }

    @Test
    void smtpSetsConfiguredReplyToHeader() throws Exception {
        JavaMailSender sender = mock(JavaMailSender.class);
        when(sender.createMimeMessage()).thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));

        MailProperties props = new MailProperties();
        props.setEnabled(true);
        props.setFrom("notifications@talentpulse.test");
        props.setFromName("TalentPulse ATS");
        props.setReplyTo("support@talentpulse.test");

        EmailService emailService = new EmailService(providerOf(sender), props);
        EmailTemplateService templates = new EmailTemplateService();
        var msg = templates.accountDeletionVerification("Asha", "asha@example.test", "123456", 15);

        assertThat(emailService.sendEmail("asha@example.test", msg, "del-1")).isTrue();
        var captor = org.mockito.ArgumentCaptor.forClass(MimeMessage.class);
        verify(sender).send(captor.capture());
        assertThat(captor.getValue().getReplyTo()[0].toString()).contains("support@talentpulse.test");
    }
}
