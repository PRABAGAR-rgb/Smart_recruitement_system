package com.ats.recruitment.service;

import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Renders HTML-escaped, readable email bodies for TalentPulse ATS workflows.
 */
@Service
public class EmailTemplateService {

    public record EmailContent(String subject, String htmlBody) {
    }

    public EmailContent teamInvitation(
            String companyName,
            String inviteeName,
            String roleLabel,
            String acceptUrl,
            String expiresAtText
    ) {
        String safeCompany = escapeHtml(companyName);
        String safeName = escapeHtml(inviteeName != null && !inviteeName.isBlank() ? inviteeName : "there");
        String safeRole = escapeHtml(roleLabel);
        String safeUrl = escapeHtml(acceptUrl);
        String safeExpires = escapeHtml(expiresAtText);

        String body = "<p>Hi " + safeName + ",</p>"
                + "<p>You have been invited to join <strong>" + safeCompany + "</strong> on TalentPulse ATS as <strong>"
                + safeRole + "</strong>.</p>"
                + "<p>This invitation expires on <strong>" + safeExpires + "</strong>.</p>"
                + "<p><a href=\"" + safeUrl + "\" style=\"display:inline-block;padding:10px 18px;background:#4f46e5;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600;\">Accept Invitation</a></p>";

        return new EmailContent(
                "Invitation to join " + companyName + " on TalentPulse ATS",
                wrapLayout("Team Invitation", body)
        );
    }

    public EmailContent jobSubmittedForApproval(
            String companyName,
            String jobTitle,
            String submitterName,
            String reviewUrl
    ) {
        String body = "<p><strong>" + escapeHtml(submitterName) + "</strong> submitted a job opening for approval at <strong>"
                + escapeHtml(companyName) + "</strong>.</p>"
                + "<p><strong>Job Title:</strong> " + escapeHtml(jobTitle) + "<br/>"
                + "<strong>Status:</strong> Pending Approval</p>"
                + "<p><a href=\"" + escapeHtml(reviewUrl) + "\">Review &amp; Approve Opening</a></p>";

        return new EmailContent(
                "Job pending approval: " + jobTitle,
                wrapLayout("Job Approval Required", body)
        );
    }

    public EmailContent jobApprovedAndPublished(
            String companyName,
            String jobTitle,
            String reviewerName,
            String comment,
            String jobUrl
    ) {
        String commentHtml = (comment != null && !comment.isBlank())
                ? "<p><strong>Reviewer Note:</strong> " + escapeHtml(comment) + "</p>"
                : "";
        String body = "<p>Your job opening <strong>" + escapeHtml(jobTitle) + "</strong> for <strong>"
                + escapeHtml(companyName) + "</strong> was approved and published by <strong>"
                + escapeHtml(reviewerName) + "</strong>.</p>"
                + commentHtml
                + "<p><a href=\"" + escapeHtml(jobUrl) + "\">View Published Opening</a></p>";

        return new EmailContent(
                "Job approved & published: " + jobTitle,
                wrapLayout("Job Opening Published", body)
        );
    }

    public EmailContent jobChangesRequested(
            String companyName,
            String jobTitle,
            String reviewerName,
            String comment,
            String manageUrl
    ) {
        String body = "<p><strong>" + escapeHtml(reviewerName) + "</strong> requested changes on your job opening <strong>"
                + escapeHtml(jobTitle) + "</strong> (" + escapeHtml(companyName) + ").</p>"
                + "<p><strong>Requested Changes:</strong> " + escapeHtml(comment) + "</p>"
                + "<p><a href=\"" + escapeHtml(manageUrl) + "\">Edit &amp; Resubmit Opening</a></p>";

        return new EmailContent(
                "Changes requested for job: " + jobTitle,
                wrapLayout("Job Changes Requested", body)
        );
    }

    public EmailContent applicationConfirmation(
            String candidateName,
            String jobTitle,
            String companyName,
            String submittedDate,
            String applicationsUrl
    ) {
        String body = "<p>Hi " + escapeHtml(candidateName) + ",</p>"
                + "<p>Thank you for applying for <strong>" + escapeHtml(jobTitle) + "</strong> at <strong>"
                + escapeHtml(companyName) + "</strong>.</p>"
                + "<p><strong>Submitted:</strong> " + escapeHtml(submittedDate) + "<br/>"
                + "<strong>Status:</strong> Submitted</p>"
                + "<p><a href=\"" + escapeHtml(applicationsUrl) + "\">Track My Applications</a></p>";

        return new EmailContent(
                "Application received: " + jobTitle + " at " + companyName,
                wrapLayout("Application Confirmation", body)
        );
    }

    public EmailContent interviewUpdate(
            String recipientName,
            String actionTitle,
            String jobTitle,
            String interviewTitle,
            String whenIst,
            int durationMinutes,
            String format,
            String locationOrLink,
            String candidateInstructions,
            String scheduleUrl
    ) {
        StringBuilder body = new StringBuilder();
        body.append("<p>Hi ").append(escapeHtml(recipientName)).append(",</p>");
        body.append("<p><strong>").append(escapeHtml(actionTitle)).append("</strong> for <strong>")
                .append(escapeHtml(jobTitle)).append("</strong>.</p>");
        body.append("<ul>");
        body.append("<li><strong>Interview:</strong> ").append(escapeHtml(interviewTitle)).append("</li>");
        body.append("<li><strong>Date &amp; Time:</strong> ").append(escapeHtml(whenIst)).append("</li>");
        body.append("<li><strong>Duration:</strong> ").append(durationMinutes).append(" minutes</li>");
        body.append("<li><strong>Format:</strong> ").append(escapeHtml(format)).append("</li>");
        if (locationOrLink != null && !locationOrLink.isBlank()) {
            body.append("<li><strong>Location / Link:</strong> ").append(escapeHtml(locationOrLink)).append("</li>");
        }
        body.append("</ul>");
        if (candidateInstructions != null && !candidateInstructions.isBlank()) {
            body.append("<p><strong>Instructions:</strong> ").append(escapeHtml(candidateInstructions)).append("</p>");
        }
        body.append("<p><a href=\"").append(escapeHtml(scheduleUrl)).append("\">Open Interview Schedule</a></p>");

        return new EmailContent(
                actionTitle + ": " + interviewTitle + " (" + jobTitle + ")",
                wrapLayout(actionTitle, body.toString())
        );
    }

    public EmailContent offerUpdate(
            String recipientName,
            String statusTitle,
            String jobTitle,
            String companyName,
            String detailsText,
            String offersUrl
    ) {
        String body = "<p>Hi " + escapeHtml(recipientName) + ",</p>"
                + "<p><strong>" + escapeHtml(statusTitle) + "</strong> for <strong>" + escapeHtml(jobTitle)
                + "</strong> at <strong>" + escapeHtml(companyName) + "</strong>.</p>"
                + "<p>" + escapeHtml(detailsText) + "</p>"
                + "<p><a href=\"" + escapeHtml(offersUrl) + "\">View Offer Details</a></p>";

        return new EmailContent(
                statusTitle + ": " + jobTitle + " (" + companyName + ")",
                wrapLayout("Offer Update", body)
        );
    }

    public EmailContent emailChangeVerification(
            String candidateName,
            String newEmail,
            String verificationCode,
            int expiresMinutes
    ) {
        String body = "<p>Hi " + escapeHtml(candidateName) + ",</p>"
                + "<p>You requested to change your TalentPulse ATS login email to <strong>"
                + escapeHtml(newEmail) + "</strong>.</p>"
                + "<p>Enter the verification code below on your Candidate Profile page within <strong>"
                + expiresMinutes + " minutes</strong>:</p>"
                + "<p style=\"font-size:24px;font-weight:700;letter-spacing:4px;color:#312e81;background:#eef2ff;display:inline-block;padding:10px 18px;border-radius:8px;\">"
                + escapeHtml(verificationCode) + "</p>"
                + "<p>If you did not request this change, you can ignore this message and your current email will remain active.</p>";

        return new EmailContent(
                "Verify your new TalentPulse ATS email address",
                wrapLayout("Verify Email Change", body)
        );
    }

    public EmailContent emailChangeCompletedNotice(
            String candidateName,
            String oldEmail,
            String newEmail,
            String profileUrl
    ) {
        String body = "<p>Hi " + escapeHtml(candidateName) + ",</p>"
                + "<p>Your TalentPulse ATS account email was changed from <strong>" + escapeHtml(oldEmail)
                + "</strong> to <strong>" + escapeHtml(newEmail) + "</strong>.</p>"
                + "<p>If you did not authorize this change, please contact support immediately.</p>"
                + "<p><a href=\"" + escapeHtml(profileUrl) + "\">View Candidate Profile</a></p>";

        return new EmailContent(
                "Security notice: Your TalentPulse ATS email was updated",
                wrapLayout("Email Address Updated", body)
        );
    }

    public EmailContent applicationStatusUpdated(
            String candidateName,
            String jobTitle,
            String companyName,
            String statusLabel,
            String nextSteps,
            String applicationsUrl
    ) {
        String safeName = escapeHtml(candidateName != null && !candidateName.isBlank() ? candidateName : "there");
        String safeCompany = escapeHtml(companyName != null && !companyName.isBlank() ? companyName : "the hiring team");
        String body = "<p>Hi " + safeName + ",</p>"
                + "<p>Your application for <strong>" + escapeHtml(jobTitle) + "</strong> at <strong>"
                + safeCompany + "</strong> has a new status update:</p>"
                + "<p><strong>Current Status:</strong> " + escapeHtml(statusLabel) + "</p>"
                + "<p><strong>Next Steps:</strong> " + escapeHtml(nextSteps) + "</p>"
                + "<p><a href=\"" + escapeHtml(applicationsUrl) + "\" style=\"display:inline-block;padding:10px 18px;background:#4f46e5;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600;\">View My Applications</a></p>";

        String statusPhrase = switch (statusLabel != null ? statusLabel.trim().toLowerCase(Locale.ROOT) : "") {
            case "under review" -> "is under review.";
            case "shortlisted" -> "is shortlisted.";
            case "interview" -> "has moved to the interview stage.";
            case "offer" -> "has an offer update.";
            case "hired" -> "is marked hired.";
            case "rejected" -> "status is rejected.";
            case "submitted" -> "is submitted.";
            default -> "status is " + (statusLabel != null ? statusLabel.toLowerCase(Locale.ROOT) : "updated") + ".";
        };
        return new EmailContent(
                "TalentPulse ATS | Your " + jobTitle + " application " + statusPhrase,
                wrapLayout("Application Status Update", body)
        );
    }

    public EmailContent candidateWelcome(
            String candidateName,
            String candidateEmail,
            String signInUrl
    ) {
        String safeName = escapeHtml(candidateName != null && !candidateName.isBlank() ? candidateName : "there");
        String body = "<p>Hi " + safeName + ",</p>"
                + "<p>Welcome to <strong>TalentPulse ATS</strong>! Your candidate account has been created for <strong>"
                + escapeHtml(candidateEmail) + "</strong>.</p>"
                + "<p>To sign in anytime, visit TalentPulse ATS and enter your registered email address and password. "
                + "Once signed in, you can complete your profile, upload your resume, and apply to open roles.</p>"
                + "<p><a href=\"" + escapeHtml(signInUrl) + "\" style=\"display:inline-block;padding:10px 18px;background:#4f46e5;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600;\">Sign In to TalentPulse ATS</a></p>";

        return new EmailContent(
                "Welcome to TalentPulse ATS",
                wrapLayout("Welcome to TalentPulse ATS", body)
        );
    }

    public EmailContent candidateLoginNotification(
            String candidateName,
            String verifiedEmail,
            String signInTimeText,
            String appUrl
    ) {
        String safeName = escapeHtml(candidateName != null && !candidateName.isBlank() ? candidateName : "there");
        String body = "<p>Hi " + safeName + ",</p>"
                + "<p>A new sign-in to your <strong>TalentPulse ATS</strong> candidate account (<strong>"
                + escapeHtml(verifiedEmail) + "</strong>) was recorded.</p>"
                + "<p><strong>Sign-in Time:</strong> " + escapeHtml(signInTimeText) + "</p>"
                + "<p>If this was you, no action is needed.</p>"
                + "<p>If you do not recognize this sign-in, please open your Candidate Profile and update your account security settings immediately.</p>"
                + "<p><a href=\"" + escapeHtml(appUrl) + "\" style=\"display:inline-block;padding:10px 18px;background:#4f46e5;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600;\">Open TalentPulse ATS</a></p>";

        return new EmailContent(
                "New sign-in to your TalentPulse ATS account",
                wrapLayout("Candidate Sign-In Alert", body)
        );
    }

    public EmailContent accountDeletionVerification(
            String candidateName,
            String verifiedEmail,
            String confirmationCode,
            int expiresMinutes
    ) {
        String safeName = escapeHtml(candidateName != null && !candidateName.isBlank() ? candidateName : "there");
        String body = "<p>Hi " + safeName + ",</p>"
                + "<p>You requested to delete the TalentPulse ATS candidate account for <strong>"
                + escapeHtml(verifiedEmail) + "</strong>.</p>"
                + "<p>Use this confirmation code within <strong>" + expiresMinutes + " minutes</strong>:</p>"
                + "<p style=\"font-size:24px;font-weight:700;letter-spacing:4px;color:#991b1b;background:#fef2f2;display:inline-block;padding:10px 18px;border-radius:8px;\">"
                + escapeHtml(confirmationCode) + "</p>"
                + "<p>If you did not request this, you can ignore this email and cancel the request in your profile.</p>";

        return new EmailContent(
                "Confirm TalentPulse ATS account deletion",
                wrapLayout("Confirm Account Deletion", body)
        );
    }

    public EmailContent accountDeletionCompleted(
            String candidateName,
            String verifiedEmail
    ) {
        String safeName = escapeHtml(candidateName != null && !candidateName.isBlank() ? candidateName : "there");
        String body = "<p>Hi " + safeName + ",</p>"
                + "<p>Your TalentPulse ATS candidate account (<strong>" + escapeHtml(verifiedEmail)
                + "</strong>) has been permanently deleted and your personal data has been removed or anonymized.</p>"
                + "<p>All active sessions have been revoked. Thank you for using TalentPulse ATS.</p>";

        return new EmailContent(
                "Your TalentPulse ATS candidate account has been deleted",
                wrapLayout("Account Deleted", body)
        );
    }

    private static String wrapLayout(String heading, String innerHtml) {
        return "<!DOCTYPE html><html><body style=\"font-family:Arial,sans-serif;background:#f8fafc;padding:24px;color:#0f172a;\">"
                + "<div style=\"max-width:600px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:12px;overflow:hidden;\">"
                + "<div style=\"background:#312e81;color:#ffffff;padding:16px 24px;\">"
                + "<h2 style=\"margin:0;font-size:18px;\">TalentPulse ATS &mdash; " + escapeHtml(heading) + "</h2>"
                + "</div>"
                + "<div style=\"padding:24px;font-size:14px;line-height:1.6;\">" + innerHtml + "</div>"
                + "<div style=\"padding:12px 24px;background:#f1f5f9;font-size:12px;color:#64748b;\">"
                + "Automated notification from TalentPulse ATS.</div>"
                + "</div></body></html>";
    }

    static String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
