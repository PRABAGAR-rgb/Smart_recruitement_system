package com.ats.recruitment.service;

import com.ats.recruitment.dto.request.CreateSupportTicketRequest;
import com.ats.recruitment.dto.response.SupportTicketResponse;
import com.ats.recruitment.entity.SupportTicket;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.SupportTicketRepository;
import com.ats.recruitment.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Manages help requests and issue reports submitted by authenticated candidates.
 */
@Service
public class SupportTicketService {

    private static final Set<String> ALLOWED_CATEGORIES = Set.of(
            "APPLICATION_ISSUE",
            "JOB_REPORT",
            "TECHNICAL_BUG",
            "ACCOUNT_HELP",
            "GENERAL"
    );

    private final SupportTicketRepository supportTicketRepository;
    private final UserRepository userRepository;
    private final JobRepository jobRepository;
    private final AuditLogService auditLogService;

    public SupportTicketService(
            SupportTicketRepository supportTicketRepository,
            UserRepository userRepository,
            JobRepository jobRepository,
            AuditLogService auditLogService
    ) {
        this.supportTicketRepository = supportTicketRepository;
        this.userRepository = userRepository;
        this.jobRepository = jobRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<SupportTicketResponse> listUserTickets(Long userId) {
        return supportTicketRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(SupportTicketResponse::from)
                .toList();
    }

    @Transactional
    public SupportTicketResponse createTicket(Long userId, CreateSupportTicketRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        String category = request.category().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_CATEGORIES.contains(category)) {
            throw new BadRequestException("Unsupported support category: " + request.category());
        }

        if (request.relatedJobId() != null && !jobRepository.existsById(request.relatedJobId())) {
            throw new ResourceNotFoundException("Related job opening not found.");
        }

        SupportTicket ticket = new SupportTicket();
        ticket.setUser(user);
        ticket.setCategory(category);
        ticket.setSubject(request.subject().trim());
        ticket.setMessage(request.message().trim());
        ticket.setRelatedJobId(request.relatedJobId());
        ticket.setStatus("OPEN");

        SupportTicket saved = supportTicketRepository.save(ticket);
        auditLogService.record(
                user,
                "SUPPORT_TICKET_CREATED",
                "SUPPORT_TICKET",
                saved.getId(),
                "Candidate submitted " + category + " support request: " + saved.getSubject()
        );

        return SupportTicketResponse.from(saved);
    }
}
