package com.ats.recruitment.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ats.recruitment.config.MailProperties;
import com.ats.recruitment.entity.EmailDeliveryEvent;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.MailDeliveryException;
import com.ats.recruitment.repository.EmailDeliveryEventRepository;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Verifies provider delivery-event webhook signatures (Svix/Resend and generic HMAC-SHA256)
 * and updates persisted {@link EmailDeliveryEvent} rows without exposing candidate PII.
 */
@Service
public class EmailWebhookService {

    private static final Logger log = LoggerFactory.getLogger(EmailWebhookService.class);

    private final MailProperties mailProperties;
    private final EmailDeliveryEventRepository eventRepository;
    private final EmailService emailService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EmailWebhookService(
            MailProperties mailProperties,
            EmailDeliveryEventRepository eventRepository,
            EmailService emailService
    ) {
        this.mailProperties = mailProperties;
        this.eventRepository = eventRepository;
        this.emailService = emailService;
    }

    public record WebhookProcessResult(boolean processed, boolean matched, String status) {
    }

    @Transactional
    public WebhookProcessResult processProviderWebhook(
            String rawPayload,
            String svixId,
            String svixTimestamp,
            String svixSignature,
            String genericSignature,
            String genericTimestamp
    ) {
        String secret = mailProperties.getWebhookSecret() != null ? mailProperties.getWebhookSecret().trim() : "";
        if (secret.isBlank()) {
            log.warn("Rejected email webhook: APP_MAIL_WEBHOOK_SECRET is not configured.");
            throw new MailDeliveryException("Email event webhook secret is not configured.");
        }
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new BadRequestException("Webhook payload is empty.");
        }

        verifySignature(secret, rawPayload, svixId, svixTimestamp, svixSignature, genericSignature, genericTimestamp);

        JsonNode root;
        try {
            root = objectMapper.readTree(rawPayload);
        } catch (JacksonException ex) {
            throw new BadRequestException("Malformed webhook JSON payload.");
        }

        String eventType = firstText(root, "type", "event", "status");
        if (eventType == null || eventType.isBlank()) {
            throw new BadRequestException("Missing email webhook event type.");
        }

        JsonNode dataNode = root.has("data") && root.get("data").isObject() ? root.get("data") : root;
        String messageId = firstText(dataNode, "email_id", "message_id", "messageId", "id");
        if (messageId == null || messageId.isBlank()) {
            messageId = firstText(root, "email_id", "message_id", "messageId");
        }

        EmailDeliveryState mappedState = mapEventTypeToState(eventType);
        if (mappedState == null) {
            log.info("Ignored unsupported email webhook eventType='{}' messageId='{}'", eventType, sanitize(messageId));
            return new WebhookProcessResult(true, false, "IGNORED");
        }

        String providerDetail = extractDiagnosticDetail(dataNode, root, eventType);
        Optional<EmailDeliveryEvent> matchedOpt = findMatchingEvent(messageId);
        if (matchedOpt.isEmpty()) {
            log.info("Email webhook received for unknown messageId='{}' eventType='{}' mappedState='{}'",
                    sanitize(messageId), eventType, mappedState);
            return new WebhookProcessResult(true, false, mappedState.name());
        }

        EmailDeliveryEvent event = matchedOpt.get();
        event.setStatus(mappedState);
        event.setDiagnosticCode("WEBHOOK_" + mappedState.name());
        event.setDiagnosticMessage(buildStateMessage(mappedState, providerDetail));
        if (providerDetail != null && !providerDetail.isBlank()) {
            event.setProviderResponse(providerDetail);
        }
        event.setLastEventAt(LocalDateTime.now(ZoneOffset.UTC));
        eventRepository.save(event);

        if (mappedState == EmailDeliveryState.BOUNCED || mappedState == EmailDeliveryState.FAILED) {
            emailService.clearDedupeKey(event.getDedupeKey(), event.getRecipientEmail());
        }

        log.info("Email webhook processed eventId={} messageId='{}' eventType='{}' state='{}'",
                event.getId(), sanitize(messageId), eventType, mappedState);

        return new WebhookProcessResult(true, true, mappedState.name());
    }

    private Optional<EmailDeliveryEvent> findMatchingEvent(String rawMessageId) {
        if (rawMessageId == null || rawMessageId.isBlank()) {
            return Optional.empty();
        }
        String trimmed = rawMessageId.trim();
        Optional<EmailDeliveryEvent> direct = eventRepository.findFirstByProviderMessageIdOrderByCreatedAtDesc(trimmed);
        if (direct.isPresent()) {
            return direct;
        }
        String stripped = trimmed.replaceAll("^<|>$", "");
        Optional<EmailDeliveryEvent> withoutBrackets = eventRepository.findFirstByProviderMessageIdOrderByCreatedAtDesc(stripped);
        if (withoutBrackets.isPresent()) {
            return withoutBrackets;
        }
        return eventRepository.findFirstByProviderMessageIdOrderByCreatedAtDesc("<" + stripped + ">");
    }

    private void verifySignature(
            String secret,
            String rawPayload,
            String svixId,
            String svixTimestamp,
            String svixSignature,
            String genericSignature,
            String genericTimestamp
    ) {
        if (svixSignature != null && !svixSignature.isBlank()) {
            if (svixId == null || svixId.isBlank() || svixTimestamp == null || svixTimestamp.isBlank()) {
                log.warn("Rejected email webhook: missing svix-id or svix-timestamp header.");
                throw new BadCredentialsException("Invalid webhook signature headers.");
            }
            verifyTimestampTolerance(svixTimestamp);

            byte[] keyBytes = decodeWebhookSecret(secret);
            String signedContent = svixId.trim() + "." + svixTimestamp.trim() + "." + rawPayload;
            String expectedBase64 = computeHmacBase64(keyBytes, signedContent);

            String[] signatures = svixSignature.trim().split("\\s+");
            for (String token : signatures) {
                String[] parts = token.split(",", 2);
                if (parts.length == 2 && "v1".equals(parts[0])) {
                    if (MessageDigest.isEqual(
                            expectedBase64.getBytes(StandardCharsets.UTF_8),
                            parts[1].trim().getBytes(StandardCharsets.UTF_8)
                    )) {
                        return;
                    }
                }
            }
            log.warn("Rejected email webhook: Svix signature verification failed.");
            throw new BadCredentialsException("Webhook signature verification failed.");
        }

        if (genericSignature != null && !genericSignature.isBlank()) {
            if (genericTimestamp != null && !genericTimestamp.isBlank()) {
                verifyTimestampTolerance(genericTimestamp);
            }
            byte[] keyBytes = decodeWebhookSecret(secret);
            String signedContent = (genericTimestamp != null && !genericTimestamp.isBlank())
                    ? genericTimestamp.trim() + "." + rawPayload
                    : rawPayload;
            String expectedHex = computeHmacHex(keyBytes, signedContent);
            String expectedBase64 = computeHmacBase64(keyBytes, signedContent);

            String candidate = genericSignature.trim();
            if (candidate.startsWith("sha256=")) {
                candidate = candidate.substring("sha256=".length());
            } else if (candidate.startsWith("v1=")) {
                candidate = candidate.substring("v1=".length());
            }
            boolean hexMatch = MessageDigest.isEqual(
                    expectedHex.getBytes(StandardCharsets.UTF_8),
                    candidate.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)
            );
            boolean b64Match = MessageDigest.isEqual(
                    expectedBase64.getBytes(StandardCharsets.UTF_8),
                    candidate.getBytes(StandardCharsets.UTF_8)
            );
            if (hexMatch || b64Match) {
                return;
            }
            log.warn("Rejected email webhook: HMAC signature verification failed.");
            throw new BadCredentialsException("Webhook signature verification failed.");
        }

        log.warn("Rejected email webhook: missing signature header.");
        throw new BadCredentialsException("Webhook signature header is required.");
    }

    private void verifyTimestampTolerance(String timestampHeader) {
        long ts;
        try {
            ts = Long.parseLong(timestampHeader.trim());
        } catch (NumberFormatException ex) {
            throw new BadCredentialsException("Invalid webhook timestamp header.");
        }
        long now = Instant.now().getEpochSecond();
        long tolerance = Math.max(30L, mailProperties.getWebhookToleranceSeconds());
        if (Math.abs(now - ts) > tolerance) {
            log.warn("Rejected email webhook: timestamp outside tolerance window ({}s).", tolerance);
            throw new BadCredentialsException("Webhook signature timestamp expired.");
        }
    }

    private static byte[] decodeWebhookSecret(String secret) {
        if (secret.startsWith("whsec_")) {
            try {
                return Base64.getDecoder().decode(secret.substring("whsec_".length()));
            } catch (IllegalArgumentException ignored) {
                return secret.getBytes(StandardCharsets.UTF_8);
            }
        }
        return secret.getBytes(StandardCharsets.UTF_8);
    }

    private static String computeHmacBase64(byte[] keyBytes, String data) {
        return Base64.getEncoder().encodeToString(computeHmacBytes(keyBytes, data));
    }

    private static String computeHmacHex(byte[] keyBytes, String data) {
        return HexFormat.of().formatHex(computeHmacBytes(keyBytes, data));
    }

    private static byte[] computeHmacBytes(byte[] keyBytes, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keyBytes, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", ex);
        }
    }

    private static EmailDeliveryState mapEventTypeToState(String eventType) {
        String normalized = eventType.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "email.delivered", "delivered" -> EmailDeliveryState.DELIVERED;
            case "email.bounced", "bounced", "bounce", "hard_bounce", "soft_bounce" -> EmailDeliveryState.BOUNCED;
            case "email.delivery_delayed", "delivery_delayed", "deferred", "delayed" -> EmailDeliveryState.DEFERRED;
            case "email.failed", "failed", "email.complained", "complained", "dropped", "rejected" -> EmailDeliveryState.FAILED;
            case "email.sent", "sent", "accepted", "processed" -> EmailDeliveryState.ACCEPTED_BY_PROVIDER;
            default -> null;
        };
    }

    private static String extractDiagnosticDetail(JsonNode dataNode, JsonNode root, String eventType) {
        if (dataNode != null && dataNode.has("bounce") && dataNode.get("bounce").isObject()) {
            String bounceMsg = firstText(dataNode.get("bounce"), "message", "type", "subType");
            if (bounceMsg != null) return sanitize(bounceMsg);
        }
        if (dataNode != null && dataNode.has("failed") && dataNode.get("failed").isObject()) {
            String failReason = firstText(dataNode.get("failed"), "reason");
            if (failReason != null) return sanitize(failReason);
        }
        String direct = firstText(dataNode, "reason", "diagnostic", "message", "description");
        if (direct != null) return sanitize(direct);
        String top = firstText(root, "reason", "diagnostic");
        return top != null ? sanitize(top) : sanitize(eventType);
    }

    private static String buildStateMessage(EmailDeliveryState state, String detail) {
        String suffix = (detail != null && !detail.isBlank()) ? " (" + detail + ")" : "";
        return switch (state) {
            case DELIVERED -> "Email delivery confirmed by mail provider" + suffix + ".";
            case BOUNCED -> "Email bounced by recipient mail server" + suffix + ".";
            case DEFERRED -> "Email delivery temporarily deferred by recipient mail server" + suffix + ".";
            case FAILED -> "Email delivery failed at mail provider" + suffix + ".";
            case ACCEPTED_BY_PROVIDER -> "Email accepted by mail server" + suffix + ".";
            default -> "Email status updated to " + state.name() + suffix + ".";
        };
    }

    private static String firstText(JsonNode node, String... keys) {
        if (node == null) return null;
        for (String k : keys) {
            if (node.hasNonNull(k)) {
                String text = node.get(k).asText();
                if (text != null && !text.isBlank()) {
                    return text.trim();
                }
            }
        }
        return null;
    }

    private static String sanitize(String value) {
        if (value == null) return null;
        String clean = value.replace('\r', ' ').replace('\n', ' ').trim().replaceAll("\\s+", " ");
        return clean.length() > 240 ? clean.substring(0, 240) : clean;
    }
}
