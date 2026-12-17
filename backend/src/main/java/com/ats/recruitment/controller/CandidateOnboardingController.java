package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CandidateOnboardingResponse;
import com.ats.recruitment.entity.OnboardingTaskStatus;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.OnboardingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Candidate endpoints for viewing candidate-appropriate onboarding details and updating
 * candidate-assigned checklist items.
 */
@RestController
@RequestMapping("/api/v1/candidate/onboarding")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateOnboardingController {

    private final OnboardingService onboardingService;

    public CandidateOnboardingController(OnboardingService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CandidateOnboardingResponse>>> listMyOnboarding(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Onboarding handoffs retrieved",
                onboardingService.listCandidateOnboarding(currentUser.getId())
        ));
    }

    @PatchMapping("/{handoffId}/tasks/{taskId}")
    public ResponseEntity<ApiResponse<CandidateOnboardingResponse>> updateCandidateTask(
            @PathVariable Long handoffId,
            @PathVariable Long taskId,
            @Valid @RequestBody CandidateTaskStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Onboarding task updated",
                onboardingService.updateCandidateTaskStatus(
                        handoffId, taskId, request.status(), currentUser.getId())
        ));
    }

    public record CandidateTaskStatusRequest(@NotNull(message = "Task status is required") OnboardingTaskStatus status) {
    }
}
