package com.ats.recruitment.controller;

import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.ResumeService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * Authorized resume file download endpoint enforcing strict candidate/recruiter/admin access checks.
 */
@RestController
@RequestMapping("/api/v1/resumes")
public class ResumeDownloadController {

    private final ResumeService resumeService;

    public ResumeDownloadController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> downloadResume(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean inline,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        ResumeService.DownloadedResume downloaded = resumeService.loadResumeForDownload(id, currentUser);
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(downloaded.fileName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(downloaded.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(downloaded.resource());
    }
}
