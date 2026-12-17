package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.HiringDecisionRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.HiringDecisionResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.HiringDecisionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Recruiter and Admin endpoints for recording and auditing formal hiring decisions.
 */
@RestController
@RequestMapping("/api/v1/manage/applications/{applicationId}")
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN')")
public class ManageHiringDecisionController {

    private final HiringDecisionService hiringDecisionService;

    public ManageHiringDecisionController(HiringDecisionService hiringDecisionService) {
        this.hiringDecisionService = hiringDecisionService;
    }

    @GetMapping("/decisions")
    public ResponseEntity<ApiResponse<List<HiringDecisionResponse>>> listDecisions(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Hiring decisions retrieved",
                hiringDecisionService.listDecisions(applicationId, currentUser)
        ));
    }

    @PostMapping("/decision")
    public ResponseEntity<ApiResponse<HiringDecisionResponse>> recordDecision(
            @PathVariable Long applicationId,
            @Valid @RequestBody HiringDecisionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Hiring decision recorded",
                        hiringDecisionService.recordDecision(applicationId, request, currentUser)
                ));
    }
}
