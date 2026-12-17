package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.SavedJobResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.SavedJobService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints for authenticated candidates to bookmark and remove published jobs.
 */
@RestController
@RequestMapping("/api/v1/candidate/saved-jobs")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateSavedJobController {

    private final SavedJobService savedJobService;

    public CandidateSavedJobController(SavedJobService savedJobService) {
        this.savedJobService = savedJobService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<SavedJobResponse>>> listSavedJobs(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Saved jobs retrieved",
                savedJobService.listSavedJobs(currentUser.getId())
        ));
    }

    @PostMapping("/{jobId}")
    public ResponseEntity<ApiResponse<SavedJobResponse>> saveJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        SavedJobResponse saved = savedJobService.saveJob(currentUser.getId(), jobId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Job saved to your bookmarks", saved));
    }

    @DeleteMapping("/{jobId}")
    public ResponseEntity<ApiResponse<Void>> removeSavedJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        savedJobService.removeSavedJob(currentUser.getId(), jobId);
        return ResponseEntity.ok(ApiResponse.ok("Job removed from saved jobs", null));
    }
}
