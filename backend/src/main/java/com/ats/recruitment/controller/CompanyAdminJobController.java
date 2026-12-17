package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.CreateJobRequest;
import com.ats.recruitment.dto.request.JobApprovalActionRequest;
import com.ats.recruitment.dto.request.UpdateJobRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CompanyAdminJobDashboardResponse;
import com.ats.recruitment.dto.response.CompanyJobPageResponse;
import com.ats.recruitment.dto.response.JobApplicationCountResponse;
import com.ats.recruitment.dto.response.JobResponse;
import com.ats.recruitment.dto.response.RecruiterApplicationResponse;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.WorkMode;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.ApplicationService;
import com.ats.recruitment.service.JobService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Dedicated Job Opening Management endpoints for the COMPANY_ADMIN role.
 * Ownership is strictly derived server-side from the authenticated admin's company.
 */
@RestController
@RequestMapping("/api/v1/company-admin/jobs")
@PreAuthorize("hasRole('COMPANY_ADMIN')")
public class CompanyAdminJobController {

    private final JobService jobService;
    private final ApplicationService applicationService;

    public CompanyAdminJobController(JobService jobService, ApplicationService applicationService) {
        this.jobService = jobService;
        this.applicationService = applicationService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<CompanyAdminJobDashboardResponse>> getDashboard(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company job dashboard retrieved",
                jobService.getCompanyAdminJobDashboard(currentUser)
        ));
    }

    @GetMapping("/pending-approval")
    public ResponseEntity<ApiResponse<List<JobResponse>>> listPendingApprovalJobs(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Pending approval jobs retrieved",
                jobService.listPendingApprovalJobsForCompanyAdmin(currentUser)
        ));
    }

    @PostMapping("/{jobId}/approve")
    public ResponseEntity<ApiResponse<JobResponse>> approveAndPublishJob(
            @PathVariable Long jobId,
            @Valid @RequestBody(required = false) JobApprovalActionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening approved and published",
                jobService.approveAndPublishCompanyJob(jobId, request, currentUser)
        ));
    }

    @PostMapping("/{jobId}/request-changes")
    public ResponseEntity<ApiResponse<JobResponse>> requestJobChanges(
            @PathVariable Long jobId,
            @Valid @RequestBody JobApprovalActionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Changes requested for job opening",
                jobService.requestChangesForCompanyJob(jobId, request, currentUser)
        ));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<CompanyJobPageResponse>> listCompanyJobs(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) EmploymentType employmentType,
            @RequestParam(required = false) WorkMode workMode,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company jobs retrieved",
                jobService.listCompanyJobs(
                        currentUser, query, status, department, employmentType, workMode, sortBy, sortDir, page, size
                )
        ));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<JobResponse>> createCompanyJob(
            @Valid @RequestBody CreateJobRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        JobResponse created = jobService.createCompanyJob(request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Job opening created successfully", created));
    }

    @GetMapping("/{jobId}")
    public ResponseEntity<ApiResponse<JobResponse>> getCompanyJobDetails(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company job details retrieved",
                jobService.getCompanyJobDetails(jobId, currentUser)
        ));
    }

    @GetMapping("/{jobId}/preview")
    public ResponseEntity<ApiResponse<JobResponse>> previewCompanyJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company job preview generated",
                jobService.previewCompanyJob(jobId, currentUser)
        ));
    }

    @GetMapping("/{jobId}/applications-count")
    public ResponseEntity<ApiResponse<JobApplicationCountResponse>> getApplicationCount(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job application count retrieved",
                jobService.getCompanyJobApplicationCount(jobId, currentUser)
        ));
    }

    @GetMapping("/{jobId}/applications")
    public ResponseEntity<ApiResponse<List<RecruiterApplicationResponse>>> listCompanyJobApplications(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Double minMatch,
            @RequestParam(required = false) String sortBy
    ) {
        jobService.requireOwnedCompanyJob(jobId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok(
                "Company job applications retrieved",
                applicationService.listJobApplications(jobId, currentUser, status, q, minMatch, sortBy)
        ));
    }

    @PutMapping("/{jobId}")
    public ResponseEntity<ApiResponse<JobResponse>> updateCompanyJob(
            @PathVariable Long jobId,
            @Valid @RequestBody UpdateJobRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening updated successfully",
                jobService.updateCompanyJob(jobId, request, currentUser)
        ));
    }

    @PatchMapping("/{jobId}/publish")
    public ResponseEntity<ApiResponse<JobResponse>> publishCompanyJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        jobService.requireOwnedCompanyJob(jobId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening published",
                jobService.publishJob(jobId, currentUser)
        ));
    }

    @PatchMapping("/{jobId}/pause")
    public ResponseEntity<ApiResponse<JobResponse>> pauseCompanyJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        jobService.requireOwnedCompanyJob(jobId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening paused",
                jobService.pauseJob(jobId, currentUser)
        ));
    }

    @PatchMapping("/{jobId}/reopen")
    public ResponseEntity<ApiResponse<JobResponse>> reopenCompanyJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        jobService.requireOwnedCompanyJob(jobId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening reopened",
                jobService.reopenJob(jobId, currentUser)
        ));
    }

    @PatchMapping("/{jobId}/close")
    public ResponseEntity<ApiResponse<JobResponse>> closeCompanyJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        jobService.requireOwnedCompanyJob(jobId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok(
                "Job opening closed",
                jobService.closeJob(jobId, currentUser)
        ));
    }

    @DeleteMapping("/{jobId}")
    public ResponseEntity<ApiResponse<Void>> deleteDraftJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        jobService.deleteDraftJob(jobId, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Draft job opening deleted successfully", null));
    }
}
