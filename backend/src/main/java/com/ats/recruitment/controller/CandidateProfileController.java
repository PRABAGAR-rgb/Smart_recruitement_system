package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.ConfirmAccountDeletionRequest;
import com.ats.recruitment.dto.request.RequestAccountDeletionRequest;
import com.ats.recruitment.dto.request.RequestEmailChangeRequest;
import com.ats.recruitment.dto.request.UpdateCandidateProfileRequest;
import com.ats.recruitment.dto.request.VerifyEmailChangeRequest;
import com.ats.recruitment.dto.response.AccountDeletionStatusResponse;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.AuthResponse;
import com.ats.recruitment.dto.response.CandidateProfileResponse;
import com.ats.recruitment.dto.response.EmailChangeStatusResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.AccountDeletionService;
import com.ats.recruitment.service.EmailChangeService;
import com.ats.recruitment.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Candidate-only profile endpoints.
 */
@RestController
@RequestMapping("/api/v1/candidate")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateProfileController {

    private final ProfileService profileService;
    private final EmailChangeService emailChangeService;
    private final AccountDeletionService accountDeletionService;

    public CandidateProfileController(
            ProfileService profileService,
            EmailChangeService emailChangeService,
            AccountDeletionService accountDeletionService
    ) {
        this.profileService = profileService;
        this.emailChangeService = emailChangeService;
        this.accountDeletionService = accountDeletionService;
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<CandidateProfileResponse>> getProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        CandidateProfileResponse profile = profileService.getCandidateProfile(currentUser.getId());
        return ResponseEntity.ok(ApiResponse.ok("Candidate profile retrieved", profile));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<CandidateProfileResponse>> updateProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateCandidateProfileRequest request
    ) {
        CandidateProfileResponse profile = profileService.updateCandidateProfile(currentUser.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Candidate profile updated", profile));
    }

    @GetMapping("/profile/picture")
    public ResponseEntity<byte[]> getProfilePicture(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        ProfileService.LoadedPicture picture = profileService.getCandidateProfilePicture(currentUser.getId());
        return ResponseEntity.ok()
                .contentType(picture.mediaType())
                .cacheControl(CacheControl.noStore())
                .body(picture.bytes());
    }

    @PostMapping(value = "/profile/picture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CandidateProfileResponse>> uploadProfilePicture(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam("file") MultipartFile file
    ) {
        CandidateProfileResponse profile = profileService.uploadCandidateProfilePicture(currentUser.getId(), file);
        return ResponseEntity.ok(ApiResponse.ok("Candidate profile picture updated", profile));
    }

    @DeleteMapping("/profile/picture")
    public ResponseEntity<ApiResponse<CandidateProfileResponse>> deleteProfilePicture(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        CandidateProfileResponse profile = profileService.deleteCandidateProfilePicture(currentUser.getId());
        return ResponseEntity.ok(ApiResponse.ok("Candidate profile picture removed", profile));
    }

    @GetMapping("/profile/email-change")
    public ResponseEntity<ApiResponse<EmailChangeStatusResponse>> getEmailChangeStatus(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Email change status retrieved",
                emailChangeService.getStatus(currentUser.getId())
        ));
    }

    @PostMapping("/profile/email-change/request")
    public ResponseEntity<ApiResponse<EmailChangeStatusResponse>> requestEmailChange(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody RequestEmailChangeRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Verification code sent to your new email address",
                emailChangeService.requestEmailChange(currentUser.getId(), request)
        ));
    }

    @PostMapping("/profile/email-change/resend")
    public ResponseEntity<ApiResponse<EmailChangeStatusResponse>> resendEmailChange(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Verification code resent",
                emailChangeService.resendVerification(currentUser.getId())
        ));
    }

    @PostMapping("/profile/email-change/cancel")
    public ResponseEntity<ApiResponse<EmailChangeStatusResponse>> cancelEmailChange(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Pending email change cancelled",
                emailChangeService.cancelEmailChange(currentUser.getId())
        ));
    }

    @PostMapping("/profile/email-change/verify")
    public ResponseEntity<ApiResponse<AuthResponse>> verifyEmailChange(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody VerifyEmailChangeRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Email address verified and updated",
                emailChangeService.verifyEmailChange(currentUser.getId(), request)
        ));
    }

    @GetMapping("/profile/delete-account")
    public ResponseEntity<ApiResponse<AccountDeletionStatusResponse>> getDeleteAccountStatus(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Account deletion status retrieved",
                accountDeletionService.getStatus(currentUser.getId())
        ));
    }

    @PostMapping("/profile/delete-account/request")
    public ResponseEntity<ApiResponse<AccountDeletionStatusResponse>> requestAccountDeletion(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody RequestAccountDeletionRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Confirmation code sent to your verified email address",
                accountDeletionService.requestDeletion(currentUser.getId(), request)
        ));
    }

    @PostMapping("/profile/delete-account/resend")
    public ResponseEntity<ApiResponse<AccountDeletionStatusResponse>> resendAccountDeletion(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Confirmation code resent to your verified email address",
                accountDeletionService.resendDeletionCode(currentUser.getId())
        ));
    }

    @PostMapping("/profile/delete-account/cancel")
    public ResponseEntity<ApiResponse<AccountDeletionStatusResponse>> cancelAccountDeletion(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Account deletion request cancelled",
                accountDeletionService.cancelDeletion(currentUser.getId())
        ));
    }

    @PostMapping("/profile/delete-account/confirm")
    public ResponseEntity<ApiResponse<Void>> confirmAccountDeletion(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody ConfirmAccountDeletionRequest request
    ) {
        accountDeletionService.confirmAndDeleteAccount(currentUser.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Your candidate account has been permanently deleted", null));
    }
}
