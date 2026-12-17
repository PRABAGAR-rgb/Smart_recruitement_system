package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.AdminCreateUserRequest;
import com.ats.recruitment.dto.request.UpdateUserRoleRequest;
import com.ats.recruitment.dto.request.UpdateUserStatusRequest;
import com.ats.recruitment.dto.response.AdminUserDetailResponse;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CompanySummary;
import com.ats.recruitment.dto.response.PageResponse;
import com.ats.recruitment.dto.response.RecruiterOption;
import com.ats.recruitment.dto.response.UserSummary;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.AdminUserService;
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
 * Admin-only endpoints for searching, inspecting, provisioning, and managing user roles and status.
 */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<List<UserSummary>>> listUsers(
            @RequestParam(required = false) Role role
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Users retrieved", adminUserService.listUsers(role)));
    }

    @GetMapping("/users/search")
    public ResponseEntity<ApiResponse<PageResponse<UserSummary>>> searchUsers(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Users retrieved",
                adminUserService.searchUsers(role, active, q, page, size)
        ));
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<ApiResponse<AdminUserDetailResponse>> getUserDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "User details retrieved",
                adminUserService.getUserDetail(id)
        ));
    }

    @PostMapping("/users")
    public ResponseEntity<ApiResponse<UserSummary>> createUser(
            @Valid @RequestBody AdminCreateUserRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        UserSummary created = adminUserService.createUser(request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("User account created successfully", created));
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<ApiResponse<UserSummary>> updateUserStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateUserStatusRequest request
    ) {
        UserSummary updated = adminUserService.updateUserStatus(id, currentUser.getId(), request.active());
        return ResponseEntity.ok(ApiResponse.ok("User status updated", updated));
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<ApiResponse<UserSummary>> updateUserRole(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateUserRoleRequest request
    ) {
        UserSummary updated = adminUserService.updateUserRole(id, currentUser.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("User role updated", updated));
    }

    @GetMapping("/companies")
    public ResponseEntity<ApiResponse<List<CompanySummary>>> listCompanies() {
        return ResponseEntity.ok(ApiResponse.ok("Companies retrieved", adminUserService.listCompanies()));
    }

    @GetMapping("/recruiters")
    public ResponseEntity<ApiResponse<List<RecruiterOption>>> listRecruiters() {
        return ResponseEntity.ok(ApiResponse.ok("Recruiters retrieved", adminUserService.listRecruiters()));
    }
}
