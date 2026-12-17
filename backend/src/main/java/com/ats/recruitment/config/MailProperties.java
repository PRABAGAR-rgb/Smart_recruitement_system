package com.ats.recruitment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Environment-backed email delivery settings for TalentPulse ATS.
 */
@ConfigurationProperties(prefix = "app.mail")
public class MailProperties {

    private boolean enabled = false;
    private String provider = "smtp";
    private String from = "no-reply@talentpulse.local";
    private String fromName = "TalentPulse ATS";
    private String replyTo = "";
    private String frontendBaseUrl = "http://localhost:5173";
    private String providerApiUrl = "https://api.resend.com/emails";
    private String providerApiKey = "";
    private String webhookSecret = "";
    private long webhookToleranceSeconds = 300;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getFrom() {
        return from;
    }

    public void setFrom(String from) {
        this.from = from;
    }

    public String getFromName() {
        return fromName;
    }

    public void setFromName(String fromName) {
        this.fromName = fromName;
    }

    public String getReplyTo() {
        return replyTo;
    }

    public void setReplyTo(String replyTo) {
        this.replyTo = replyTo;
    }

    public String getFrontendBaseUrl() {
        return frontendBaseUrl;
    }

    public void setFrontendBaseUrl(String frontendBaseUrl) {
        this.frontendBaseUrl = frontendBaseUrl;
    }

    public String getProviderApiUrl() {
        return providerApiUrl;
    }

    public void setProviderApiUrl(String providerApiUrl) {
        this.providerApiUrl = providerApiUrl;
    }

    public String getProviderApiKey() {
        return providerApiKey;
    }

    public void setProviderApiKey(String providerApiKey) {
        this.providerApiKey = providerApiKey;
    }

    public String getWebhookSecret() {
        return webhookSecret;
    }

    public void setWebhookSecret(String webhookSecret) {
        this.webhookSecret = webhookSecret;
    }

    public long getWebhookToleranceSeconds() {
        return webhookToleranceSeconds;
    }

    public void setWebhookToleranceSeconds(long webhookToleranceSeconds) {
        this.webhookToleranceSeconds = webhookToleranceSeconds;
    }
}
