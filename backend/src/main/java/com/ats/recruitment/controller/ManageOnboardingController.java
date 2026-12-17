package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.CreateOnboardingTaskRequest;
import com.ats.recruitment.dto.request.UpdateOnboardingHandoffRequest;
import com.ats.recruitment.dto.request.UpdateOnboardingTaskRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.InterviewerOption;
import com.ats.recruitment.dto.response.StaffOnboardingHandoffResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.OnboardingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Recruiter and Admin endpoints for managing onboarding handoffs and configurable tasks.
 */
@RestController
@RequestMapping("/api/v1/manage/onboarding")
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN')")
public class ManageOnboardingController {

    private final OnboardingService onboardingService;

    public ManageOnboardingController(OnboardingService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @GetMapping("/staff-options")
    public ResponseEntity<ApiResponse<List<InterviewerOption>>> listStaffOptions() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Staff owner options retrieved",
                onboardingService.listStaffOptions()
        ));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<StaffOnboardingHandoffResponse>>> listManagedHandoffs(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Onboarding handoffs retrieved",
                onboardingService.listManagedHandoffs(currentUser)
        ));
    }

    @GetMapping("/{handoffId}")
    public ResponseEntity<ApiResponse<StaffOnboardingHandoffResponse>> getManagedHandoff(
            @PathVariable Long handoffId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Onboarding handoff details retrieved",
                onboardingService.getManagedHandoff(handoffId, currentUser)
        ));
    }

    @PutMapping("/{handoffId}")
    public ResponseEntity<ApiResponse<StaffOnboardingHandoffResponse>> updateHandoff(
            @PathVariable Long handoffId,
            @Valid @RequestBody UpdateOnboardingHandoffRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Onboarding handoff updated",
                onboardingService.updateHandoff(handoffId, request, currentUser)
        ));
    }

    @PostMapping("/{handoffId}/tasks")
    public ResponseEntity<ApiResponse<StaffOnboardingHandoffResponse>> addTask(
            @PathVariable Long handoffId,
            @Valid @RequestBody CreateOnboardingTaskRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Onboarding task added",
                        onboardingService.addTask(handoffId, request, currentUser)
                ));
    }

    @PatchMapping("/{handoffId}/tasks/{taskId}")
    public ResponseEntity<ApiResponse<StaffOnboardingHandoffResponse>> updateTask(
            @PathVariable Long handoffId,
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateOnboardingTaskRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Onboarding task updated",
                onboardingService.updateTask(handoffId, taskId, request, currentUser)
        ));
    }
}
