package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.CancelInterviewRequest;
import com.ats.recruitment.dto.request.RescheduleInterviewRequest;
import com.ats.recruitment.dto.request.ScheduleInterviewRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.InterviewerOption;
import com.ats.recruitment.dto.response.StaffInterviewResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.InterviewService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Recruiter and Admin endpoints for scheduling, rescheduling, cancelling, and completing interviews.
 */
@RestController
@RequestMapping("/api/v1/manage")
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN')")
public class ManageInterviewController {

    private final InterviewService interviewService;

    public ManageInterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @GetMapping("/interviewers")
    public ResponseEntity<ApiResponse<List<InterviewerOption>>> listInterviewers(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interviewers retrieved",
                interviewService.listSelectableInterviewers(currentUser)
        ));
    }

    @GetMapping("/interviews")
    public ResponseEntity<ApiResponse<List<StaffInterviewResponse>>> listManagedInterviews(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Managed interviews retrieved",
                interviewService.listManagedInterviews(currentUser)
        ));
    }

    @GetMapping("/applications/{applicationId}/interviews")
    public ResponseEntity<ApiResponse<List<StaffInterviewResponse>>> listApplicationInterviews(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Application interviews retrieved",
                interviewService.listApplicationInterviews(applicationId, currentUser)
        ));
    }

    @PostMapping("/interviews")
    public ResponseEntity<ApiResponse<StaffInterviewResponse>> scheduleInterview(
            @Valid @RequestBody ScheduleInterviewRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        StaffInterviewResponse created = interviewService.scheduleInterview(request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Interview scheduled successfully", created));
    }

    @PutMapping("/interviews/{interviewId}/reschedule")
    public ResponseEntity<ApiResponse<StaffInterviewResponse>> rescheduleInterview(
            @PathVariable Long interviewId,
            @Valid @RequestBody RescheduleInterviewRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interview rescheduled successfully",
                interviewService.rescheduleInterview(interviewId, request, currentUser)
        ));
    }

    @PostMapping("/interviews/{interviewId}/cancel")
    public ResponseEntity<ApiResponse<StaffInterviewResponse>> cancelInterview(
            @PathVariable Long interviewId,
            @Valid @RequestBody(required = false) CancelInterviewRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interview cancelled",
                interviewService.cancelInterview(interviewId, request, currentUser)
        ));
    }

    @PostMapping("/interviews/{interviewId}/complete")
    public ResponseEntity<ApiResponse<StaffInterviewResponse>> completeInterview(
            @PathVariable Long interviewId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Interview marked as completed",
                interviewService.completeInterview(interviewId, currentUser)
        ));
    }
}
