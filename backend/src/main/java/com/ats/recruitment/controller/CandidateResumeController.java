package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.ResumeResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.ResumeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Candidate-only endpoints for uploading, replacing, parsing, and managing private PDF resumes.
 */
@RestController
@RequestMapping("/api/v1/candidate/resumes")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateResumeController {

    private final ResumeService resumeService;

    public CandidateResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ResumeResponse>>> listResumes(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Resumes retrieved",
                resumeService.listCandidateResumes(currentUser.getId())
        ));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ResumeResponse>> uploadResume(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "true") boolean primary
    ) {
        ResumeResponse uploaded = resumeService.uploadResume(currentUser.getId(), file, primary);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Resume uploaded successfully", uploaded));
    }

    @PostMapping(value = "/{id}/replace", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ResumeResponse>> replaceResume(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestPart("file") MultipartFile file
    ) {
        ResumeResponse replaced = resumeService.replaceResume(currentUser.getId(), id, file);
        return ResponseEntity.ok(ApiResponse.ok("Resume replaced successfully", replaced));
    }

    @PostMapping("/{id}/parse")
    public ResponseEntity<ApiResponse<ResumeResponse>> reparseResume(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Resume parsing completed",
                resumeService.reparseResume(currentUser.getId(), id)
        ));
    }

    @PatchMapping("/{id}/primary")
    public ResponseEntity<ApiResponse<ResumeResponse>> setPrimary(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Primary resume updated",
                resumeService.setPrimaryResume(currentUser.getId(), id)
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteResume(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        resumeService.deleteResume(currentUser.getId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Resume deleted", null));
    }
}
