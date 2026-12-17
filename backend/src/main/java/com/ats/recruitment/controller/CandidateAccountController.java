package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.ChangePasswordRequest;
import com.ats.recruitment.dto.request.NotificationPreferencesRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.NotificationPreferencesResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.CandidateAccountService;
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
 * Candidate account settings endpoints (password updates and notification preferences).
 */
@RestController
@RequestMapping("/api/v1/candidate/account")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateAccountController {

    private final CandidateAccountService candidateAccountService;

    public CandidateAccountController(CandidateAccountService candidateAccountService) {
        this.candidateAccountService = candidateAccountService;
    }

    @PutMapping("/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        candidateAccountService.changePassword(currentUser.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Password updated successfully", null));
    }

    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<NotificationPreferencesResponse>> getPreferences(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Notification preferences retrieved",
                candidateAccountService.getPreferences(currentUser.getId())
        ));
    }

    @PutMapping("/preferences")
    public ResponseEntity<ApiResponse<NotificationPreferencesResponse>> updatePreferences(
            @Valid @RequestBody NotificationPreferencesRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        NotificationPreferencesResponse updated =
                candidateAccountService.updatePreferences(currentUser.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Notification preferences updated", updated));
    }
}
