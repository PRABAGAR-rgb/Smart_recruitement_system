package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CandidateDashboardResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.CandidateDashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Candidate dashboard overview aggregation endpoint.
 */
@RestController
@RequestMapping("/api/v1/candidate/dashboard")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateDashboardController {

    private final CandidateDashboardService candidateDashboardService;

    public CandidateDashboardController(CandidateDashboardService candidateDashboardService) {
        this.candidateDashboardService = candidateDashboardService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<CandidateDashboardResponse>> getDashboard(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Candidate dashboard retrieved",
                candidateDashboardService.getDashboard(currentUser.getId())
        ));
    }
}
