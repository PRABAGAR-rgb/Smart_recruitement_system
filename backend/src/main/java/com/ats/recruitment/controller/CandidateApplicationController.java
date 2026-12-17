package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.ApplyJobRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CandidateApplicationResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Candidate-only endpoints for submitting job applications and tracking personal application status.
 */
@RestController
@RequestMapping("/api/v1/candidate/applications")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateApplicationController {

    private final ApplicationService applicationService;

    public CandidateApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CandidateApplicationResponse>> apply(
            @Valid @RequestBody ApplyJobRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        CandidateApplicationResponse created = applicationService.applyToJob(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Application submitted successfully", created));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CandidateApplicationResponse>>> listMyApplications(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Applications retrieved",
                applicationService.listCandidateApplications(currentUser.getId())
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CandidateApplicationResponse>> getMyApplication(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Application details retrieved",
                applicationService.getCandidateApplication(currentUser.getId(), id)
        ));
    }
}
