package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.SubmitInterviewFeedbackRequest;
import com.ats.recruitment.dto.request.UpdateInterviewStatusRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.InterviewerDashboardResponse;
import com.ats.recruitment.dto.response.StaffInterviewResponse;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.InterviewType;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.InterviewService;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Staff endpoints for assigned interviewers to review interview context and submit feedback.
 */
@RestController
@RequestMapping("/api/v1/interviews")
@PreAuthorize("hasAnyRole('INTERVIEWER', 'RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN')")
public class InterviewerController {

    private final InterviewService interviewService;

    public InterviewerController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<InterviewerDashboardResponse>> getDashboard(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interviewer dashboard retrieved",
                interviewService.getInterviewerDashboard(currentUser.getId())
        ));
    }

    @GetMapping("/assigned")
    public ResponseEntity<ApiResponse<List<StaffInterviewResponse>>> listAssignedInterviews(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) InterviewStatus status,
            @RequestParam(required = false) InterviewType interviewType,
            @RequestParam(required = false) String date
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Assigned interviews retrieved",
                interviewService.listAssignedInterviews(currentUser.getId(), q, status, interviewType, date)
        ));
    }

    @GetMapping("/{interviewId}")
    public ResponseEntity<ApiResponse<StaffInterviewResponse>> getInterviewDetail(
            @PathVariable Long interviewId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interview details retrieved",
                interviewService.getAuthorizedStaffInterview(interviewId, currentUser)
        ));
    }

    @PatchMapping("/{interviewId}/status")
    public ResponseEntity<ApiResponse<StaffInterviewResponse>> updateAssignedStatus(
            @PathVariable Long interviewId,
            @Valid @RequestBody UpdateInterviewStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interview status updated",
                interviewService.updateAssignedInterviewStatus(interviewId, request, currentUser)
        ));
    }

    @PutMapping("/{interviewId}/feedback")
    public ResponseEntity<ApiResponse<StaffInterviewResponse>> submitFeedback(
            @PathVariable Long interviewId,
            @Valid @RequestBody SubmitInterviewFeedbackRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interview feedback saved",
                interviewService.submitFeedback(interviewId, request, currentUser)
        ));
    }

    @PostMapping("/{interviewId}/feedback")
    public ResponseEntity<ApiResponse<StaffInterviewResponse>> submitFeedbackPost(
            @PathVariable Long interviewId,
            @Valid @RequestBody SubmitInterviewFeedbackRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interview feedback saved",
                interviewService.submitFeedback(interviewId, request, currentUser)
        ));
    }
}
