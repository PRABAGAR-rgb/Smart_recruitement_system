package com.ats.recruitment.controller;

import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.entity.InterviewType;
import com.ats.recruitment.service.ApplicationService;
import com.ats.recruitment.service.SystemSettingsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Exposes the configured application pipeline stages and enabled interview types for authenticated UI clients.
 */
@RestController
@RequestMapping("/api/v1/pipeline")
public class PipelineController {

    private final ApplicationService applicationService;
    private final SystemSettingsService settingsService;

    public PipelineController(
            ApplicationService applicationService,
            SystemSettingsService settingsService
    ) {
        this.applicationService = applicationService;
        this.settingsService = settingsService;
    }

    @GetMapping("/stages")
    public ResponseEntity<ApiResponse<List<String>>> getStages() {
        return ResponseEntity.ok(ApiResponse.ok("Pipeline stages retrieved", applicationService.getConfiguredStages()));
    }

    @GetMapping("/interview-types")
    public ResponseEntity<ApiResponse<List<InterviewType>>> getEnabledInterviewTypes() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Enabled interview types retrieved",
                settingsService.getEnabledInterviewTypes()
        ));
    }
}
