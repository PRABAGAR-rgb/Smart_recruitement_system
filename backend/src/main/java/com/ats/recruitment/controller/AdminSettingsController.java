package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.UpdateRecruitmentSettingsRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.RecruitmentSettingsResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.SystemSettingsService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin-only endpoints for reading and updating system-wide recruitment workflow settings.
 */
@RestController
@RequestMapping("/api/v1/admin/settings")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class AdminSettingsController {

    private final SystemSettingsService settingsService;

    public AdminSettingsController(SystemSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<RecruitmentSettingsResponse>> getSettings() {
        return ResponseEntity.ok(ApiResponse.ok(
                "System recruitment settings retrieved",
                settingsService.getAdminSettings()
        ));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<RecruitmentSettingsResponse>> updateSettings(
            @Valid @RequestBody UpdateRecruitmentSettingsRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "System recruitment settings updated",
                settingsService.updateSettings(request, currentUser)
        ));
    }
}
