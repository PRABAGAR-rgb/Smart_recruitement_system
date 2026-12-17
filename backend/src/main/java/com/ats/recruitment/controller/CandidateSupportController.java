package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.CreateSupportTicketRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.SupportTicketResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.SupportTicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints for authenticated candidates to submit support requests/issue reports and view their status.
 */
@RestController
@RequestMapping("/api/v1/candidate/support")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateSupportController {

    private final SupportTicketService supportTicketService;

    public CandidateSupportController(SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<SupportTicketResponse>>> listMySupportTickets(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Support requests retrieved",
                supportTicketService.listUserTickets(currentUser.getId())
        ));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SupportTicketResponse>> createSupportTicket(
            @Valid @RequestBody CreateSupportTicketRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        SupportTicketResponse created = supportTicketService.createTicket(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Support request submitted successfully", created));
    }
}
