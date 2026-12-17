package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.OperationalReportResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.OperationalReportService;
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
 * Role-scoped operational reporting endpoint for Recruiters (owned jobs) and Admins (all jobs).
 */
@RestController
@RequestMapping("/api/v1/manage/reports")
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN')")
public class ManageReportController {

    private final OperationalReportService reportService;

    public ManageReportController(OperationalReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/operational")
    public ResponseEntity<ApiResponse<OperationalReportResponse>> getOperationalReport(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Operational report retrieved",
                reportService.getOperationalReport(currentUser, jobId, fromDate, toDate)
        ));
    }
}
