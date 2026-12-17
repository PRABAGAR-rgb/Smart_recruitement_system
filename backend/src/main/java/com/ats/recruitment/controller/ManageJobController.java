package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.JobUpsertRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.JobResponse;
import com.ats.recruitment.dto.response.ManageTeamOptionsResponse;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.WorkMode;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.JobService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Recruiter and Admin endpoints for creating, editing, publishing, closing, and archiving jobs.
 */
@RestController
@RequestMapping("/api/v1/manage/jobs")
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN')")
public class ManageJobController {

    private final JobService jobService;

    public ManageJobController(JobService jobService) {
        this.jobService = jobService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<JobResponse>>> listManagedJobs(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) EmploymentType employmentType,
            @RequestParam(required = false) WorkMode workMode
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Managed jobs retrieved",
                jobService.listManagedJobs(currentUser, status, q, department, employmentType, workMode)
        ));
    }

    @GetMapping("/team-options")
    public ResponseEntity<ApiResponse<ManageTeamOptionsResponse>> getTeamOptions(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Hiring team options retrieved",
                jobService.getManagedTeamOptions(currentUser)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobResponse>> getManagedJob(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Managed job retrieved",
                jobService.getManagedJob(id, currentUser)
        ));
    }

    @GetMapping("/{id}/preview")
    public ResponseEntity<ApiResponse<JobResponse>> previewManagedJob(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Candidate-facing job preview retrieved",
                jobService.getManagedJob(id, currentUser)
        ));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<JobResponse>> createJob(
            @Valid @RequestBody JobUpsertRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        JobResponse created = jobService.createJob(request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Job opening created successfully", created));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<JobResponse>> updateJob(
            @PathVariable Long id,
            @Valid @RequestBody JobUpsertRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening updated successfully",
                jobService.updateJob(id, request, currentUser)
        ));
    }

    @PostMapping("/{id}/submit-approval")
    public ResponseEntity<ApiResponse<JobResponse>> submitForApproval(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening submitted for approval",
                jobService.submitForApproval(id, currentUser)
        ));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<JobResponse>> publishJob(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening published",
                jobService.publishJob(id, currentUser)
        ));
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<ApiResponse<JobResponse>> pauseJob(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening paused",
                jobService.pauseJob(id, currentUser)
        ));
    }

    @PostMapping("/{id}/reopen")
    public ResponseEntity<ApiResponse<JobResponse>> reopenJob(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening reopened",
                jobService.reopenJob(id, currentUser)
        ));
    }

    @PostMapping("/{id}/fill")
    public ResponseEntity<ApiResponse<JobResponse>> markFilled(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening marked as filled",
                jobService.markJobFilled(id, currentUser)
        ));
    }

    @PostMapping("/{id}/duplicate")
    public ResponseEntity<ApiResponse<JobResponse>> duplicateJob(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        JobResponse duplicated = jobService.duplicateJob(id, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Job opening duplicated into a new draft", duplicated));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<ApiResponse<JobResponse>> closeJob(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening closed",
                jobService.closeJob(id, currentUser)
        ));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<JobResponse>> archiveJob(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening archived",
                jobService.archiveJob(id, currentUser)
        ));
    }
}
