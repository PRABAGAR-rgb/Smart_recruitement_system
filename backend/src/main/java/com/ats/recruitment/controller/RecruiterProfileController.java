package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.UpdateRecruiterProfileRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.RecruiterProfileResponse;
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
 * Recruiter-only profile endpoints.
 */
@RestController
@RequestMapping("/api/v1/recruiter")
@PreAuthorize("hasRole('RECRUITER')")
public class RecruiterProfileController {

    private final ProfileService profileService;

    public RecruiterProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<RecruiterProfileResponse>> getProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        RecruiterProfileResponse profile = profileService.getRecruiterProfile(currentUser.getId());
        return ResponseEntity.ok(ApiResponse.ok("Recruiter profile retrieved", profile));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<RecruiterProfileResponse>> updateProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateRecruiterProfileRequest request
    ) {
        RecruiterProfileResponse profile = profileService.updateRecruiterProfile(currentUser.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Recruiter profile updated", profile));
    }

    @GetMapping("/profile/picture")
    public ResponseEntity<byte[]> getProfilePicture(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        ProfileService.LoadedPicture picture = profileService.getRecruiterProfilePicture(currentUser.getId());
        return ResponseEntity.ok()
                .contentType(picture.mediaType())
                .cacheControl(CacheControl.noStore())
                .body(picture.bytes());
    }

    @PostMapping(value = "/profile/picture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<RecruiterProfileResponse>> uploadProfilePicture(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam("file") MultipartFile file
    ) {
        RecruiterProfileResponse profile = profileService.uploadRecruiterProfilePicture(currentUser.getId(), file);
        return ResponseEntity.ok(ApiResponse.ok("Recruiter profile picture updated", profile));
    }

    @DeleteMapping("/profile/picture")
    public ResponseEntity<ApiResponse<RecruiterProfileResponse>> deleteProfilePicture(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        RecruiterProfileResponse profile = profileService.deleteRecruiterProfilePicture(currentUser.getId());
        return ResponseEntity.ok(ApiResponse.ok("Recruiter profile picture removed", profile));
    }
}
