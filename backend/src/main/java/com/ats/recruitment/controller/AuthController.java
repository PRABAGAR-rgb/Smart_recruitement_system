package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.AcceptInvitationRequest;
import com.ats.recruitment.dto.request.LoginRequest;
import com.ats.recruitment.dto.request.RegisterRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.AuthResponse;
import com.ats.recruitment.dto.response.InvitationDetailsResponse;
import com.ats.recruitment.dto.response.UserSummary;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.AuthService;
import com.ats.recruitment.service.CompanyTeamAccessService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public authentication endpoints (register, login) and current authenticated user lookup.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final CompanyTeamAccessService companyTeamAccessService;

    public AuthController(AuthService authService, CompanyTeamAccessService companyTeamAccessService) {
        this.authService = authService;
        this.companyTeamAccessService = companyTeamAccessService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Candidate account registered successfully", response));
    }

    @PostMapping("/resend-welcome-email")
    public ResponseEntity<ApiResponse<AuthService.WelcomeEmailOutcome>> resendWelcomeEmail(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Welcome email processed",
                authService.resendWelcomeEmail(currentUser.getId())
        ));
    }

    @PostMapping("/resend-login-email")
    public ResponseEntity<ApiResponse<AuthService.WelcomeEmailOutcome>> resendLoginEmail(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Login notification email processed",
                authService.resendLoginEmail(currentUser.getId())
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.ok("Login successful", response));
    }

    @GetMapping("/invitations/{token}")
    public ResponseEntity<ApiResponse<InvitationDetailsResponse>> getInvitationDetails(@PathVariable String token) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Invitation retrieved",
                companyTeamAccessService.getInvitationDetails(token)
        ));
    }

    @PostMapping("/invitations/{token}/accept")
    public ResponseEntity<ApiResponse<AuthResponse>> acceptInvitation(
            @PathVariable String token,
            @Valid @RequestBody AcceptInvitationRequest request
    ) {
        AuthResponse response = companyTeamAccessService.acceptInvitation(token, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Invitation accepted and account activated", response));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserSummary>> me(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        UserSummary summary = authService.getCurrentUser(currentUser.getId());
        return ResponseEntity.ok(ApiResponse.ok("Authenticated user retrieved", summary));
    }
}
