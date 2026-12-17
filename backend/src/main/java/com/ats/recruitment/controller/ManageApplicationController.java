package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.CreateApplicationNoteRequest;
import com.ats.recruitment.dto.request.UpdateApplicationStageRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.RecruiterApplicationResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Recruiter and Admin endpoints for reviewing job applications, refreshing match scores,
 * transitioning stages, and recording private notes.
 */
@RestController
@RequestMapping("/api/v1/manage")
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN')")
public class ManageApplicationController {

    private final ApplicationService applicationService;

    public ManageApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping("/applications")
    public ResponseEntity<ApiResponse<List<RecruiterApplicationResponse>>> listManagedApplications(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Double minMatch,
            @RequestParam(required = false) String sortBy
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Managed applications retrieved",
                applicationService.listManagedApplications(currentUser, jobId, status, q, minMatch, sortBy)
        ));
    }

    @GetMapping("/jobs/{jobId}/applications")
    public ResponseEntity<ApiResponse<List<RecruiterApplicationResponse>>> listJobApplications(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Double minMatch,
            @RequestParam(required = false) String sortBy
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job applications retrieved",
                applicationService.listJobApplications(jobId, currentUser, status, q, minMatch, sortBy)
        ));
    }

    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<ApiResponse<RecruiterApplicationResponse>> getManagedApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Application details retrieved",
                applicationService.getManagedApplication(applicationId, currentUser)
        ));
    }

    @PostMapping("/applications/{applicationId}/recalculate-match")
    public ResponseEntity<ApiResponse<RecruiterApplicationResponse>> recalculateMatch(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Candidate match score recalculated",
                applicationService.recalculateMatch(applicationId, currentUser)
        ));
    }

    @PatchMapping("/applications/{applicationId}/stage")
    public ResponseEntity<ApiResponse<RecruiterApplicationResponse>> updateStage(
            @PathVariable Long applicationId,
            @Valid @RequestBody UpdateApplicationStageRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Application stage updated",
                applicationService.updateApplicationStage(applicationId, request, currentUser)
        ));
    }

    @PostMapping("/applications/{applicationId}/retry-status-email")
    public ResponseEntity<ApiResponse<RecruiterApplicationResponse>> retryStatusEmail(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Candidate notification email retry processed",
                applicationService.retryStatusEmail(applicationId, currentUser)
        ));
    }

    @PostMapping("/applications/{applicationId}/notes")
    public ResponseEntity<ApiResponse<RecruiterApplicationResponse>> addNote(
            @PathVariable Long applicationId,
            @Valid @RequestBody CreateApplicationNoteRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Internal note recorded",
                        applicationService.addInternalNote(applicationId, request, currentUser)
                ));
    }
}
