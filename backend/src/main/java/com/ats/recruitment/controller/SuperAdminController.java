package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.CompanyApprovalRequest;
import com.ats.recruitment.dto.request.CompanyRegistrationRequest;
import com.ats.recruitment.dto.request.ModerateJobRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CompanyGovernanceResponse;
import com.ats.recruitment.dto.response.ModeratedJobResponse;
import com.ats.recruitment.dto.response.SuperAdminOverviewResponse;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.JobModerationStatus;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.PlatformAnalyticsExportService;
import com.ats.recruitment.service.SuperAdminService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

import java.time.LocalDate;
import java.util.List;

/**
 * Platform-wide Super Admin endpoints for dashboard counts, company approvals & suspension,
 * and reported job moderation.
 */
@RestController
@RequestMapping("/api/v1/super-admin")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class SuperAdminController {

    private final SuperAdminService superAdminService;
    private final PlatformAnalyticsExportService platformAnalyticsExportService;

    public SuperAdminController(
            SuperAdminService superAdminService,
            PlatformAnalyticsExportService platformAnalyticsExportService
    ) {
        this.superAdminService = superAdminService;
        this.platformAnalyticsExportService = platformAnalyticsExportService;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<SuperAdminOverviewResponse>> getOverview() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Platform overview retrieved",
                superAdminService.getPlatformOverview()
        ));
    }

    @GetMapping("/role-hierarchy")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<RoleHierarchyTier>>> getRoleHierarchy() {
        List<RoleHierarchyTier> hierarchy = List.of(
                new RoleHierarchyTier("SUPER_ADMIN", "Super Admin", "Complete platform control", "/admin/dashboard"),
                new RoleHierarchyTier("COMPANY_ADMIN", "Company Admin", "Company and vacancy management", "/company/dashboard"),
                new RoleHierarchyTier("RECRUITER", "Recruiter / HR", "Hiring and applicant management", "/recruiter/dashboard"),
                new RoleHierarchyTier("CANDIDATE", "Candidate", "Job search and applications", "/candidate/dashboard")
        );
        return ResponseEntity.ok(ApiResponse.ok("Role hierarchy retrieved", hierarchy));
    }

    public record RoleHierarchyTier(
            String role,
            String title,
            String subtitle,
            String dashboardPath
    ) {
    }

    @GetMapping("/companies")
    public ResponseEntity<ApiResponse<List<CompanyGovernanceResponse>>> listCompanies(
            @RequestParam(required = false) CompanyApprovalStatus approvalStatus,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String q
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Platform companies retrieved",
                superAdminService.listCompanies(approvalStatus, active, q)
        ));
    }

    @PostMapping("/companies")
    public ResponseEntity<ApiResponse<CompanyGovernanceResponse>> createCompany(
            @Valid @RequestBody CompanyRegistrationRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Company created and approved",
                        superAdminService.createApprovedCompany(request, currentUser)
                ));
    }

    @PatchMapping("/companies/{id}/approval")
    public ResponseEntity<ApiResponse<CompanyGovernanceResponse>> reviewApproval(
            @PathVariable Long id,
            @Valid @RequestBody CompanyApprovalRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company registration decision recorded",
                superAdminService.reviewCompanyApproval(id, request, currentUser)
        ));
    }

    @PatchMapping("/companies/{id}/status")
    public ResponseEntity<ApiResponse<CompanyGovernanceResponse>> updateCompanyStatus(
            @PathVariable Long id,
            @Valid @RequestBody CompanyStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company status updated",
                superAdminService.updateCompanyStatus(id, request.active(), request.note(), currentUser)
        ));
    }

    @GetMapping("/jobs")
    public ResponseEntity<ApiResponse<List<ModeratedJobResponse>>> listJobs(
            @RequestParam(required = false) JobModerationStatus moderationStatus,
            @RequestParam(required = false) Boolean reportedOnly,
            @RequestParam(required = false) String q
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Jobs for moderation retrieved",
                superAdminService.listJobsForModeration(moderationStatus, reportedOnly, q)
        ));
    }

    @PatchMapping("/jobs/{id}/moderate")
    public ResponseEntity<ApiResponse<ModeratedJobResponse>> moderateJob(
            @PathVariable Long id,
            @Valid @RequestBody ModerateJobRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Job moderation updated",
                superAdminService.moderateJob(id, request, currentUser)
        ));
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> exportPlatformAnalytics(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(defaultValue = "filtered") String scope,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        PlatformAnalyticsExportService.ExportPayload payload = platformAnalyticsExportService.exportPlatformAnalytics(
                currentUser, format, scope, jobId, fromDate, toDate
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + payload.filename() + "\"")
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .body(payload.bytes());
    }

    public record CompanyStatusRequest(
            @NotNull(message = "Active flag is required") Boolean active,
            @Size(max = 500, message = "Note must not exceed 500 characters") String note
    ) {
    }
}
