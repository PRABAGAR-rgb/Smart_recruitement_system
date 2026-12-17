package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.service.EmailWebhookService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Signed delivery-event webhook endpoint for transactional email providers.
 */
@RestController
@RequestMapping("/api/v1/webhooks")
public class EmailWebhookController {

    private final EmailWebhookService emailWebhookService;

    public EmailWebhookController(EmailWebhookService emailWebhookService) {
        this.emailWebhookService = emailWebhookService;
    }

    @PostMapping("/email-events")
    public ResponseEntity<ApiResponse<EmailWebhookService.WebhookProcessResult>> receiveEmailEvent(
            @RequestBody String rawPayload,
            @RequestHeader(value = "svix-id", required = false) String svixId,
            @RequestHeader(value = "svix-timestamp", required = false) String svixTimestamp,
            @RequestHeader(value = "svix-signature", required = false) String svixSignature,
            @RequestHeader(value = "X-Webhook-Signature", required = false) String genericSignature,
            @RequestHeader(value = "X-Signature-Timestamp", required = false) String genericTimestamp
    ) {
        EmailWebhookService.WebhookProcessResult result = emailWebhookService.processProviderWebhook(
                rawPayload,
                svixId,
                svixTimestamp,
                svixSignature,
                genericSignature,
                genericTimestamp
        );
        return ResponseEntity.ok(ApiResponse.ok("Email webhook processed", result));
    }
}
