package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.JobResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.JobService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public endpoints for browsing and searching published (OPEN) job openings.
 */
@RestController
@RequestMapping("/api/v1/jobs")
public class PublicJobController {

    private final JobService jobService;

    public PublicJobController(JobService jobService) {
        this.jobService = jobService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<JobResponse>>> listPublishedJobs(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String employmentType,
            @RequestParam(required = false) String workMode,
            @RequestParam(required = false) Integer maxExperience,
            @RequestParam(required = false) String skill
    ) {
        List<JobResponse> jobs = jobService.listPublishedJobs(
                q, location, department, employmentType, workMode, maxExperience, skill
        );
        return ResponseEntity.ok(ApiResponse.ok("Published jobs retrieved", jobs));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobResponse>> getPublishedJob(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Job details retrieved", jobService.getPublishedJob(id)));
    }

    @PostMapping("/{id}/report")
    public ResponseEntity<ApiResponse<Void>> reportJob(
            @PathVariable Long id,
            @Valid @RequestBody ReportJobRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        jobService.reportPublicJob(id, request.reason(), currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Job reported for administrator review", null));
    }

    public record ReportJobRequest(
            @NotBlank(message = "Report reason is required")
            @Size(min = 5, max = 500, message = "Report reason must be between 5 and 500 characters")
            String reason
    ) {
    }
}
