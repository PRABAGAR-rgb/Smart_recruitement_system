package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.UpdateInterviewerProfileRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.InterviewerProfileResponse;
import com.ats.recruitment.security.AuthenticatedUser;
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
 * Interviewer-only profile and avatar endpoints.
 */
@RestController
@RequestMapping("/api/v1/interviewer")
@PreAuthorize("hasRole('INTERVIEWER')")
public class InterviewerProfileController {

    private final ProfileService profileService;

    public InterviewerProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<InterviewerProfileResponse>> getProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interviewer profile retrieved",
                profileService.getInterviewerProfile(currentUser.getId())
        ));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<InterviewerProfileResponse>> updateProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateInterviewerProfileRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interviewer profile updated",
                profileService.updateInterviewerProfile(currentUser.getId(), request)
        ));
    }

    @GetMapping("/profile/picture")
    public ResponseEntity<byte[]> getProfilePicture(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        ProfileService.LoadedPicture picture = profileService.getInterviewerProfilePicture(currentUser.getId());
        return ResponseEntity.ok()
                .contentType(picture.mediaType())
                .cacheControl(CacheControl.noStore())
                .body(picture.bytes());
    }

    @PostMapping(value = "/profile/picture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<InterviewerProfileResponse>> uploadProfilePicture(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interviewer profile picture updated",
                profileService.uploadInterviewerProfilePicture(currentUser.getId(), file)
        ));
    }

    @DeleteMapping("/profile/picture")
    public ResponseEntity<ApiResponse<InterviewerProfileResponse>> deleteProfilePicture(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interviewer profile picture removed",
                profileService.deleteInterviewerProfilePicture(currentUser.getId())
        ));
    }
}
