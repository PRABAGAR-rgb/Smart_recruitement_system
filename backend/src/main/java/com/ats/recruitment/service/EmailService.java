package com.ats.recruitment.service;

import com.ats.recruitment.config.MailProperties;
import com.ats.recruitment.service.EmailTemplateService.EmailContent;
import jakarta.mail.Address;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.Transport;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reusable email delivery service supporting both SMTP and webhook-capable transactional
 * HTTP providers (such as Resend) with idempotent deduplication and non-sensitive diagnostics.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final Duration DEDUPE_WINDOW = Duration.ofMinutes(5);
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(10);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final MailProperties mailProperties;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, Instant> recentDeliveries = new ConcurrentHashMap<>();

    @Autowired
    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider, MailProperties mailProperties) {
        this(mailSenderProvider, mailProperties, HttpClient.newBuilder().connectTimeout(HTTP_TIMEOUT).build());
    }

    EmailService(ObjectProvider<JavaMailSender> mailSenderProvider, MailProperties mailProperties, HttpClient httpClient) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailProperties = mailProperties;
        this.httpClient = httpClient;
    }

    public String getFrontendBaseUrl() {
        String base = mailProperties.getFrontendBaseUrl();
        if (base == null || base.isBlank()) {
            return "http://localhost:5173";
        }
        return base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    public String getProviderName() {
        String raw = mailProperties.getProvider();
        if (raw == null || raw.isBlank()) {
            return "smtp";
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    public void clearDedupeKey(String dedupeKey, String recipient) {
        if (dedupeKey == null || dedupeKey.isBlank() || recipient == null || recipient.isBlank()) {
            return;
        }
        recentDeliveries.remove(dedupeKey + "::" + recipient.trim().toLowerCase(Locale.ROOT));
    }

    public record EmailDeliveryResult(
            EmailDeliveryState state,
            boolean delivered,
            boolean dryRun,
            String diagnosticCode,
            String message,
            String recipient,
            String providerHost,
            String messageId,
            String providerResponse
    ) {
        public EmailDeliveryResult(boolean delivered, boolean dryRun, String diagnosticCode, String message) {
            this(
                    dryRun ? EmailDeliveryState.DRY_RUN
                            : (delivered
                                ? ("DEDUPLICATED".equals(diagnosticCode)
                                    ? EmailDeliveryState.DEDUPLICATED
                                    : EmailDeliveryState.ACCEPTED_BY_PROVIDER)
                                : EmailDeliveryState.FAILED),
                    delivered,
                    dryRun,
                    diagnosticCode,
                    message,
                    null,
                    null,
                    null,
                    null
            );
        }

        public static EmailDeliveryResult deliveredResult() {
            return new EmailDeliveryResult(
                    EmailDeliveryState.ACCEPTED_BY_PROVIDER,
                    true,
                    false,
                    "SMTP_ACCEPTED",
                    "Email accepted by mail server.",
                    null,
                    "smtp",
                    null,
                    "250 OK"
            );
        }
    }

    @Async
    public void sendEmailAsync(String toEmail, EmailContent content, String dedupeKey) {
        sendEmail(toEmail, content, dedupeKey);
    }

    public boolean sendEmail(String toEmail, EmailContent content, String dedupeKey) {
        EmailDeliveryResult result = sendEmailWithOutcome(toEmail, content, dedupeKey);
        if ("DEDUPLICATED".equals(result.diagnosticCode()) || result.state() == EmailDeliveryState.DEDUPLICATED) {
            return false;
        }
        return result.delivered() || result.dryRun();
    }

    public EmailDeliveryResult sendEmailWithOutcome(String toEmail, EmailContent content, String dedupeKey) {
        return sendEmailInternal(toEmail, content, dedupeKey);
    }

    private EmailDeliveryResult sendEmailInternal(String toEmail, EmailContent content, String dedupeKey) {
        if (toEmail == null || toEmail.isBlank() || !toEmail.contains("@") || content == null) {
            return new EmailDeliveryResult(
                    EmailDeliveryState.SKIPPED_NO_EMAIL,
                    false,
                    false,
                    "NO_RECIPIENT",
                    "No valid recipient email address.",
                    toEmail,
                    null,
                    null,
                    null
            );
        }
        String normalizedRecipient = toEmail.trim().toLowerCase(Locale.ROOT);
        if (isDuplicate(dedupeKey, normalizedRecipient)) {
            log.debug("Suppressed duplicate email send for recipient='{}' key='{}'", normalizedRecipient, dedupeKey);
            return new EmailDeliveryResult(
                    EmailDeliveryState.DEDUPLICATED,
                    true,
                    false,
                    "DEDUPLICATED",
                    "Duplicate email suppressed (already accepted by mail server recently).",
                    normalizedRecipient,
                    null,
                    null,
                    null
            );
        }

        if (!mailProperties.isEnabled()) {
            markDelivered(dedupeKey, normalizedRecipient);
            log.info("[MAIL-DRY-RUN] Email queued/simulated only (not sent) provider='{}' recipient='{}' subject='{}'",
                    getProviderName(), normalizedRecipient, content.subject());
            return new EmailDeliveryResult(
                    EmailDeliveryState.DRY_RUN,
                    false,
                    true,
                    "MAIL_DISABLED",
                    "Email delivery is disabled (APP_MAIL_ENABLED=false).",
                    normalizedRecipient,
                    "dry-run",
                    null,
                    null
            );
        }

        String senderAddress = mailProperties.getFrom() != null ? mailProperties.getFrom().trim() : "";
        if (senderAddress.isBlank() || !senderAddress.contains("@")) {
            log.warn("Invalid APP_MAIL_FROM sender configuration; cannot send email to='{}'", normalizedRecipient);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "INVALID_SENDER",
                    "Sender address (APP_MAIL_FROM) is missing or invalid.",
                    normalizedRecipient,
                    null,
                    null,
                    null
            );
        }

        if ("resend".equals(getProviderName())) {
            return sendViaResendApi(normalizedRecipient, content, dedupeKey, senderAddress);
        }

        return sendViaSmtp(normalizedRecipient, content, dedupeKey, senderAddress);
    }

    private static final java.util.Set<String> PERSONAL_WEBMAIL_DOMAINS = java.util.Set.of(
            "gmail.com", "googlemail.com", "yahoo.com", "outlook.com", "hotmail.com", "live.com", "icloud.com"
    );

    private EmailDeliveryResult sendViaResendApi(
            String normalizedRecipient,
            EmailContent content,
            String dedupeKey,
            String senderAddress
    ) {
        if (isUnalignedOrPersonalDomain(senderAddress)) {
            log.warn("Provider 'resend' requires a verified company domain aligned with APP_MAIL_FROM; refusing unaligned sender='{}'",
                    senderAddress);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "INVALID_SENDER_DOMAIN",
                    "Transactional provider requires a verified company domain in APP_MAIL_FROM (personal/local domains are not allowed).",
                    normalizedRecipient,
                    "api.resend.com",
                    null,
                    null
            );
        }
        String apiKey = mailProperties.getProviderApiKey() != null ? mailProperties.getProviderApiKey().trim() : "";
        String apiUrl = mailProperties.getProviderApiUrl() != null && !mailProperties.getProviderApiUrl().isBlank()
                ? mailProperties.getProviderApiUrl().trim()
                : "https://api.resend.com/emails";
        URI uri;
        try {
            uri = URI.create(apiUrl);
        } catch (IllegalArgumentException ex) {
            log.warn("Invalid APP_MAIL_PROVIDER_API_URL for recipient='{}'", normalizedRecipient);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "PROVIDER_URL_INVALID",
                    "Email provider API URL is invalid.",
                    normalizedRecipient,
                    apiUrl,
                    null,
                    null
            );
        }
        String providerHost = uri.getHost() != null ? uri.getHost() : "api.resend.com";

        if (apiKey.isBlank()) {
            log.warn("APP_MAIL_PROVIDER_API_KEY is missing for provider='resend' recipient='{}'", normalizedRecipient);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "PROVIDER_API_KEY_MISSING",
                    "Email provider API key (APP_MAIL_PROVIDER_API_KEY) is not configured.",
                    normalizedRecipient,
                    providerHost,
                    null,
                    null
            );
        }

        String fromHeader = mailProperties.getFromName() != null && !mailProperties.getFromName().isBlank()
                ? mailProperties.getFromName().trim() + " <" + senderAddress + ">"
                : senderAddress;

        String replyTo = resolveReplyTo(senderAddress);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("from", fromHeader);
        payload.put("to", List.of(normalizedRecipient));
        payload.put("reply_to", replyTo);
        payload.put("subject", content.subject());
        payload.put("text", toPlainText(content.htmlBody()));
        payload.put("html", content.htmlBody());

        try {
            String jsonBody = objectMapper.writeValueAsString(payload);
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(uri)
                    .timeout(HTTP_TIMEOUT)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
            if (dedupeKey != null && !dedupeKey.isBlank()) {
                reqBuilder.header("Idempotency-Key", dedupeKey);
            }

            HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int statusCode = response.statusCode();
            String safeBody = sanitizeMessage(response.body());

            if (statusCode >= 200 && statusCode < 300) {
                String providerId = null;
                try {
                    JsonNode node = objectMapper.readTree(response.body());
                    if (node != null && node.hasNonNull("id")) {
                        providerId = node.get("id").asString();
                    }
                } catch (JacksonException ignored) {
                    // Best-effort id extraction
                }
                markDelivered(dedupeKey, normalizedRecipient);
                String providerSummary = "HTTP " + statusCode + " accepted";
                log.info("Email accepted by provider='resend' host='{}' sender='{}' recipient='{}' subject='{}' messageId='{}' status={}",
                        providerHost, senderAddress, normalizedRecipient, content.subject(), providerId, statusCode);
                return new EmailDeliveryResult(
                        EmailDeliveryState.ACCEPTED_BY_PROVIDER,
                        true,
                        false,
                        "PROVIDER_ACCEPTED",
                        "Email accepted by mail server (" + providerHost + ").",
                        normalizedRecipient,
                        providerHost,
                        providerId,
                        providerSummary
                );
            }

            String errDetail = extractProviderErrorMessage(response.body(), safeBody);
            String diagCode = "PROVIDER_HTTP_" + statusCode;
            log.warn("Email rejected by provider='resend' host='{}' sender='{}' recipient='{}' status={} detail='{}'",
                    providerHost, senderAddress, normalizedRecipient, statusCode, errDetail);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    diagCode,
                    "Mail provider rejected request (" + diagCode + "): " + errDetail,
                    normalizedRecipient,
                    providerHost,
                    null,
                    errDetail
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Provider HTTP send interrupted host='{}' recipient='{}'", providerHost, normalizedRecipient);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "PROVIDER_INTERRUPTED",
                    "Email request to mail provider was interrupted.",
                    normalizedRecipient,
                    providerHost,
                    null,
                    null
            );
        } catch (IOException ex) {
            String safeMsg = sanitizeMessage(ex.getMessage());
            log.warn("Provider HTTP send failed host='{}' sender='{}' recipient='{}' [{}]: {}",
                    providerHost, senderAddress, normalizedRecipient, ex.getClass().getSimpleName(), safeMsg);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "PROVIDER_CONNECT_FAILED",
                    "Unable to reach mail provider (" + providerHost + ").",
                    normalizedRecipient,
                    providerHost,
                    null,
                    safeMsg
            );
        }
    }

    private EmailDeliveryResult sendViaSmtp(
            String normalizedRecipient,
            EmailContent content,
            String dedupeKey,
            String senderAddress
    ) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.warn("JavaMailSender bean unavailable; skipping email to='{}' subject='{}'",
                    normalizedRecipient, content.subject());
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "SMTP_UNAVAILABLE",
                    "Mail sender is not configured.",
                    normalizedRecipient,
                    null,
                    null,
                    null
            );
        }

        String providerHost = "smtp";
        if (mailSender instanceof JavaMailSenderImpl impl) {
            String host = impl.getHost();
            if (host == null || host.isBlank() || "smtp.example.com".equalsIgnoreCase(host.trim())) {
                log.warn("SMTP host is missing or placeholder ('{}'); cannot deliver email to='{}'",
                        host, normalizedRecipient);
                return new EmailDeliveryResult(
                        EmailDeliveryState.FAILED,
                        false,
                        false,
                        "SMTP_HOST_PLACEHOLDER",
                        "SMTP host is not configured.",
                        normalizedRecipient,
                        host,
                        null,
                        null
                );
            }
            providerHost = host.trim() + ":" + impl.getPort();
            if (senderAddress.endsWith(".local")) {
                log.warn("Sender address '{}' uses non-routable '.local' domain on SMTP host '{}'",
                        senderAddress, providerHost);
            }
        }

        String messageId = null;
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name()
            );
            helper.setFrom(senderAddress, mailProperties.getFromName());
            helper.setReplyTo(resolveReplyTo(senderAddress));
            helper.setTo(normalizedRecipient);
            helper.setSubject(content.subject());
            helper.setText(toPlainText(content.htmlBody()), content.htmlBody());
            message.saveChanges();
            messageId = message.getMessageID();

            if (mailSender instanceof JavaMailSenderImpl impl) {
                return sendViaSmtpTransport(impl, message, normalizedRecipient, content.subject(), dedupeKey, senderAddress, providerHost, messageId);
            }

            mailSender.send(message);
            markDelivered(dedupeKey, normalizedRecipient);
            log.info("Email accepted by mail sender recipient='{}' subject='{}' messageId='{}'",
                    normalizedRecipient, content.subject(), messageId);
            return new EmailDeliveryResult(
                    EmailDeliveryState.ACCEPTED_BY_PROVIDER,
                    true,
                    false,
                    "SMTP_ACCEPTED",
                    "Email accepted by mail server.",
                    normalizedRecipient,
                    providerHost,
                    messageId,
                    "Accepted"
            );
        } catch (MailAuthenticationException ex) {
            log.warn("SMTP authentication failed host='{}' sender='{}' recipient='{}': {}",
                    providerHost, senderAddress, normalizedRecipient, sanitizeMessage(ex.getMessage()));
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "SMTP_AUTH_FAILED",
                    "SMTP authentication failed. Check mail username and app password.",
                    normalizedRecipient,
                    providerHost,
                    messageId,
                    sanitizeMessage(ex.getMessage())
            );
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            log.warn("Email delivery failed host='{}' sender='{}' recipient='{}' [{}]: {}",
                    providerHost, senderAddress, normalizedRecipient, ex.getClass().getSimpleName(),
                    sanitizeMessage(ex.getMessage()));
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "SMTP_SEND_FAILED",
                    "Unable to submit email to SMTP provider.",
                    normalizedRecipient,
                    providerHost,
                    messageId,
                    sanitizeMessage(ex.getMessage())
            );
        }
    }

    private String resolveReplyTo(String senderAddress) {
        String configured = mailProperties.getReplyTo() != null ? mailProperties.getReplyTo().trim() : "";
        if (!configured.isBlank() && configured.contains("@")) {
            return configured;
        }
        return senderAddress;
    }

    private static boolean isUnalignedOrPersonalDomain(String email) {
        int atIdx = email != null ? email.lastIndexOf('@') : -1;
        if (email == null || atIdx < 0 || atIdx == email.length() - 1) {
            return true;
        }
        String domain = email.substring(atIdx + 1).trim().toLowerCase(Locale.ROOT);
        return domain.endsWith(".local") || PERSONAL_WEBMAIL_DOMAINS.contains(domain);
    }

    private EmailDeliveryResult sendViaSmtpTransport(
            JavaMailSenderImpl impl,
            MimeMessage message,
            String recipient,
            String subject,
            String dedupeKey,
            String senderAddress,
            String providerHost,
            String messageId
    ) {
        String protocol = impl.getProtocol() != null && !impl.getProtocol().isBlank() ? impl.getProtocol() : "smtp";
        RecordingTransportListener listener = new RecordingTransportListener();
        Transport transport = null;
        try {
            transport = impl.getSession().getTransport(protocol);
            transport.addTransportListener(listener);
            transport.connect(impl.getHost(), impl.getPort(), impl.getUsername(), impl.getPassword());
            Address[] recipients = message.getAllRecipients();
            transport.sendMessage(message, recipients);

            String smtpResponse = "Accepted by SMTP";
            int returnCode = extractIntProperty(transport, "getLastReturnCode", 250);
            String rawResponse = sanitizeMessage(extractStringProperty(transport, "getLastServerResponse"));
            if (rawResponse != null && !rawResponse.isBlank()) {
                smtpResponse = rawResponse;
            }

            if (listener.isRejected()) {
                log.warn("SMTP rejected recipient host='{}' sender='{}' recipient='{}' messageId='{}' code={} response='{}'",
                        providerHost, senderAddress, recipient, messageId, returnCode, smtpResponse);
                return new EmailDeliveryResult(
                        EmailDeliveryState.FAILED,
                        false,
                        false,
                        "SMTP_RECIPIENT_REJECTED",
                        "Mail server rejected recipient address.",
                        recipient,
                        providerHost,
                        messageId,
                        smtpResponse
                );
            }

            markDelivered(dedupeKey, recipient);
            log.info("Email accepted by SMTP provider host='{}' sender='{}' recipient='{}' subject='{}' messageId='{}' code={} response='{}'",
                    providerHost, senderAddress, recipient, subject, messageId, returnCode, smtpResponse);
            return new EmailDeliveryResult(
                    EmailDeliveryState.ACCEPTED_BY_PROVIDER,
                    true,
                    false,
                    "SMTP_ACCEPTED",
                    "Email accepted by mail server (" + providerHost + ").",
                    recipient,
                    providerHost,
                    messageId,
                    smtpResponse
            );
        } catch (AuthenticationFailedException ex) {
            String safeMsg = sanitizeMessage(ex.getMessage());
            log.warn("SMTP authentication failed host='{}' sender='{}' recipient='{}': {}",
                    providerHost, senderAddress, recipient, safeMsg);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "SMTP_AUTH_FAILED",
                    "SMTP authentication failed. Verify MAIL_USERNAME and MAIL_PASSWORD.",
                    recipient,
                    providerHost,
                    messageId,
                    safeMsg
            );
        } catch (SendFailedException ex) {
            int code = extractIntProperty(ex, "getReturnCode", -1);
            String safeMsg = sanitizeMessage(ex.getMessage());
            String diagCode = code > 0 ? "SMTP_REJECTED_" + code : "SMTP_RECIPIENT_INVALID";
            String userMsg = code > 0
                    ? "Mail provider rejected the message (SMTP " + code + ")."
                    : "Mail server rejected the recipient or sender address.";
            log.warn("SMTP send/recipient failure host='{}' sender='{}' recipient='{}' messageId='{}' code={}: {}",
                    providerHost, senderAddress, recipient, messageId, code, safeMsg);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    diagCode,
                    userMsg,
                    recipient,
                    providerHost,
                    messageId,
                    safeMsg
            );
        } catch (MessagingException ex) {
            String safeMsg = sanitizeMessage(ex.getMessage());
            log.warn("SMTP transport error host='{}' sender='{}' recipient='{}' messageId='{}': {}",
                    providerHost, senderAddress, recipient, messageId, safeMsg);
            return new EmailDeliveryResult(
                    EmailDeliveryState.FAILED,
                    false,
                    false,
                    "SMTP_CONNECT_OR_SEND_FAILED",
                    "Unable to connect or submit message to SMTP provider (" + providerHost + ").",
                    recipient,
                    providerHost,
                    messageId,
                    safeMsg
            );
        } finally {
            if (transport != null) {
                try {
                    transport.close();
                } catch (MessagingException ignored) {
                    // Best-effort transport close
                }
            }
        }
    }

    private String extractProviderErrorMessage(String rawBody, String fallback) {
        if (rawBody != null && !rawBody.isBlank()) {
            try {
                JsonNode node = objectMapper.readTree(rawBody);
                if (node != null && node.hasNonNull("message")) {
                    return sanitizeMessage(node.get("message").asString());
                }
                if (node != null && node.hasNonNull("error")) {
                    return sanitizeMessage(node.get("error").asString());
                }
            } catch (JacksonException ignored) {
                // Fall back to sanitized body
            }
        }
        return fallback != null && !fallback.isBlank() ? fallback : "Provider rejected request";
    }

    private static int extractIntProperty(Object target, String methodName, int fallback) {
        if (target == null) return fallback;
        try {
            Object val = target.getClass().getMethod(methodName).invoke(target);
            return val instanceof Number num ? num.intValue() : fallback;
        } catch (ReflectiveOperationException | SecurityException | IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private static String extractStringProperty(Object target, String methodName) {
        if (target == null) return null;
        try {
            Object val = target.getClass().getMethod(methodName).invoke(target);
            return val != null ? val.toString() : null;
        } catch (ReflectiveOperationException | SecurityException | IllegalArgumentException ignored) {
            return null;
        }
    }

    private static String toPlainText(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        String text = html
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|li|h[1-6])>", "\n")
                .replaceAll("<[^>]+>", " ")
                .replace("&mdash;", "-")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n\\s+", "\n")
                .trim();
        return text;
    }

    private static String sanitizeMessage(String raw) {
        if (raw == null) return null;
        String singleLine = raw.replace('\r', ' ').replace('\n', ' ').trim().replaceAll("\\s+", " ");
        return singleLine.length() > 240 ? singleLine.substring(0, 240) : singleLine;
    }

    private boolean isDuplicate(String dedupeKey, String recipient) {
        if (dedupeKey == null || dedupeKey.isBlank()) {
            return false;
        }
        Instant now = Instant.now();
        recentDeliveries.entrySet().removeIf(e -> Duration.between(e.getValue(), now).compareTo(DEDUPE_WINDOW) > 0);
        String composite = dedupeKey + "::" + recipient;
        Instant previous = recentDeliveries.get(composite);
        return previous != null && Duration.between(previous, now).compareTo(DEDUPE_WINDOW) <= 0;
    }

    private void markDelivered(String dedupeKey, String recipient) {
        if (dedupeKey == null || dedupeKey.isBlank()) {
            return;
        }
        recentDeliveries.put(dedupeKey + "::" + recipient, Instant.now());
    }
}
