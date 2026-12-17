package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.AssignJobRecruiterRequest;
import com.ats.recruitment.dto.request.CompanyInviteRecruiterRequest;
import com.ats.recruitment.dto.request.InviteCompanyMemberRequest;
import com.ats.recruitment.dto.request.UpdateCompanyMemberRoleRequest;
import com.ats.recruitment.dto.request.UpdateCompanyMemberStatusRequest;
import com.ats.recruitment.dto.request.UpdateCompanyProfileRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CompanyAdminOverviewResponse;
import com.ats.recruitment.dto.response.CompanyGovernanceResponse;
import com.ats.recruitment.dto.response.CompanyTeamAccessResponse;
import com.ats.recruitment.dto.response.JobResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.CompanyAdminService;
import com.ats.recruitment.service.CompanyAnalyticsExportService;
import com.ats.recruitment.service.CompanyTeamAccessService;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Single-company administration endpoints for {@code COMPANY_ADMIN} users.
 * Company identity is always resolved server-side from the authenticated caller.
 */
@RestController
@RequestMapping("/api/v1/company-admin")
@PreAuthorize("hasRole('COMPANY_ADMIN')")
public class CompanyAdminController {

    private final CompanyAdminService companyAdminService;
    private final CompanyTeamAccessService companyTeamAccessService;
    private final CompanyAnalyticsExportService analyticsExportService;

    public CompanyAdminController(
            CompanyAdminService companyAdminService,
            CompanyTeamAccessService companyTeamAccessService,
            CompanyAnalyticsExportService analyticsExportService
    ) {
        this.companyAdminService = companyAdminService;
        this.companyTeamAccessService = companyTeamAccessService;
        this.analyticsExportService = analyticsExportService;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<CompanyAdminOverviewResponse>> getOverview(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company overview retrieved",
                companyAdminService.getCompanyOverview(currentUser)
        ));
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<CompanyGovernanceResponse>> getProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company profile retrieved",
                companyAdminService.getCompanyProfile(currentUser)
        ));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<CompanyGovernanceResponse>> updateProfile(
            @Valid @RequestBody UpdateCompanyProfileRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company profile updated",
                companyAdminService.updateCompanyProfile(request, currentUser)
        ));
    }

    @GetMapping("/recruiters")
    public ResponseEntity<ApiResponse<List<CompanyAdminOverviewResponse.CompanyRecruiterMemberResponse>>> listRecruiters(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company recruiters retrieved",
                companyAdminService.listCompanyRecruiters(currentUser)
        ));
    }

    @PostMapping("/recruiters")
    public ResponseEntity<ApiResponse<CompanyAdminOverviewResponse.CompanyRecruiterMemberResponse>> inviteRecruiter(
            @Valid @RequestBody CompanyInviteRecruiterRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Recruiter account added to company",
                        companyAdminService.inviteRecruiter(request, currentUser)
                ));
    }

    @PatchMapping("/jobs/{jobId}/assign-recruiter")
    public ResponseEntity<ApiResponse<JobResponse>> assignRecruiter(
            @PathVariable Long jobId,
            @Valid @RequestBody AssignJobRecruiterRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Recruiter assigned to job opening",
                companyAdminService.assignRecruiterToJob(jobId, request, currentUser)
        ));
    }

    @GetMapping("/team")
    public ResponseEntity<ApiResponse<CompanyTeamAccessResponse>> getTeamAccess(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Company team access retrieved",
                companyTeamAccessService.getTeamAccess(currentUser)
        ));
    }

    @PostMapping("/team/invitations")
    public ResponseEntity<ApiResponse<CompanyTeamAccessResponse.CompanyInvitationItem>> inviteMember(
            @Valid @RequestBody InviteCompanyMemberRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Team invitation created",
                        companyTeamAccessService.inviteMember(request, currentUser)
                ));
    }

    @PostMapping("/team/invitations/{invitationId}/resend")
    public ResponseEntity<ApiResponse<CompanyTeamAccessResponse.CompanyInvitationItem>> resendInvitation(
            @PathVariable Long invitationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Invitation resent",
                companyTeamAccessService.resendInvitation(invitationId, currentUser)
        ));
    }

    @PostMapping("/team/invitations/{invitationId}/revoke")
    public ResponseEntity<ApiResponse<CompanyTeamAccessResponse.CompanyInvitationItem>> revokeInvitation(
            @PathVariable Long invitationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Invitation revoked",
                companyTeamAccessService.revokeInvitation(invitationId, currentUser)
        ));
    }

    @PatchMapping("/team/members/{userId}/role")
    public ResponseEntity<ApiResponse<CompanyTeamAccessResponse.CompanyTeamMemberItem>> updateMemberRole(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateCompanyMemberRoleRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Member role updated",
                companyTeamAccessService.updateMemberRole(userId, request, currentUser)
        ));
    }

    @PatchMapping("/team/members/{userId}/status")
    public ResponseEntity<ApiResponse<CompanyTeamAccessResponse.CompanyTeamMemberItem>> updateMemberStatus(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateCompanyMemberStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Member account status updated",
                companyTeamAccessService.updateMemberStatus(userId, request, currentUser)
        ));
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> exportCompanyAnalytics(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        CompanyAnalyticsExportService.ExportPayload payload = analyticsExportService.exportCompanyAnalytics(
                currentUser, format, jobId, fromDate, toDate
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + payload.filename() + "\"")
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .body(payload.bytes());
    }
}
