package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CandidateInterviewResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.InterviewService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Candidate-only endpoint returning upcoming and past interviews without private staff feedback.
 */
@RestController
@RequestMapping("/api/v1/candidate/interviews")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateInterviewController {

    private final InterviewService interviewService;

    public CandidateInterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CandidateInterviewResponse>>> listMyInterviews(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Candidate interviews retrieved",
                interviewService.listCandidateInterviews(currentUser.getId())
        ));
    }
}
