package com.ats.recruitment.service;

import com.ats.recruitment.dto.response.AuditLogResponse;
import com.ats.recruitment.dto.response.PageResponse;
import com.ats.recruitment.entity.AuditLog;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.repository.AuditLogRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Records and queries non-sensitive audit events for administrative review.
 */
@Service
public class AuditLogService {

    private static final int MAX_SUMMARY_LENGTH = 590;

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditLogService(AuditLogRepository auditLogRepository, UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void record(
            User actor,
            String action,
            String entityType,
            Long entityId,
            String summary
    ) {
        AuditLog entry = new AuditLog();
        entry.setActorUser(actor);
        entry.setActorEmail(actor != null ? actor.getEmail() : "system@talentpulse.local");
        entry.setActorRole(actor != null ? actor.getRole().name() : "SYSTEM");
        entry.setAction(sanitizeToken(action, 60));
        entry.setEntityType(sanitizeToken(entityType, 40));
        entry.setEntityId(entityId);
        entry.setSummary(truncate(summary));
        auditLogRepository.save(entry);
    }

    @Transactional
    public void record(
            AuthenticatedUser currentUser,
            String action,
            String entityType,
            Long entityId,
            String summary
    ) {
        User actor = currentUser != null
                ? userRepository.findById(currentUser.getId()).orElse(null)
                : null;
        if (actor != null) {
            record(actor, action, entityType, entityId, summary);
            return;
        }
        AuditLog entry = new AuditLog();
        entry.setActorEmail(currentUser != null ? currentUser.getUsername() : "system@talentpulse.local");
        entry.setActorRole(currentUser != null ? currentUser.getRole().name() : "SYSTEM");
        entry.setAction(sanitizeToken(action, 60));
        entry.setEntityType(sanitizeToken(entityType, 40));
        entry.setEntityId(entityId);
        entry.setSummary(truncate(summary));
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> queryLogs(
            String action,
            String entityType,
            Long actorUserId,
            LocalDate fromDate,
            LocalDate toDate,
            String query,
            int page,
            int size
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("From date cannot be after To date.");
        }

        String actionFilter = trimToNull(action);
        String entityFilter = trimToNull(entityType);
        String qNorm = query == null ? null : trimToNull(query.toLowerCase(Locale.ROOT));

        List<AuditLogResponse> filtered = auditLogRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .filter(log -> actionFilter == null || log.getAction().equalsIgnoreCase(actionFilter))
                .filter(log -> entityFilter == null || log.getEntityType().equalsIgnoreCase(entityFilter))
                .filter(log -> actorUserId == null
                        || (log.getActorUser() != null && log.getActorUser().getId().equals(actorUserId)))
                .filter(log -> {
                    if (log.getCreatedAt() == null) return false;
                    LocalDate date = log.getCreatedAt().toLocalDate();
                    if (fromDate != null && date.isBefore(fromDate)) return false;
                    return toDate == null || !date.isAfter(toDate);
                })
                .filter(log -> qNorm == null || matchesSearch(log, qNorm))
                .map(AuditLogResponse::from)
                .toList();

        return PageResponse.of(filtered, page, size);
    }

    private static boolean matchesSearch(AuditLog log, String qNorm) {
        return contains(log.getSummary(), qNorm)
                || contains(log.getActorEmail(), qNorm)
                || contains(log.getAction(), qNorm)
                || contains(log.getEntityType(), qNorm)
                || (log.getActorUser() != null && contains(log.getActorUser().getFullName(), qNorm))
                || (log.getEntityId() != null && String.valueOf(log.getEntityId()).equals(qNorm));
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String sanitizeToken(String raw, int maxLen) {
        String cleaned = raw == null ? "UNKNOWN" : raw.trim().toUpperCase(Locale.ROOT);
        return cleaned.length() > maxLen ? cleaned.substring(0, maxLen) : cleaned;
    }

    private static String truncate(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Action recorded.";
        }
        String trimmed = raw.trim();
        return trimmed.length() > MAX_SUMMARY_LENGTH
                ? trimmed.substring(0, MAX_SUMMARY_LENGTH) + "..."
                : trimmed;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
