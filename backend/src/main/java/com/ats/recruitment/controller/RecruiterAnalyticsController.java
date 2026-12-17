package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.RecruiterAnalyticsResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.RecruiterAnalyticsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Recruiter and Admin analytics endpoint scoped strictly to the caller's authorized jobs.
 */
@RestController
@RequestMapping("/api/v1/manage/analytics")
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN')")
public class RecruiterAnalyticsController {

    private final RecruiterAnalyticsService analyticsService;

    public RecruiterAnalyticsController(RecruiterAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<RecruiterAnalyticsResponse>> getAnalytics(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Recruitment analytics retrieved",
                analyticsService.getAnalytics(currentUser, jobId, fromDate, toDate)
        ));
    }
}
