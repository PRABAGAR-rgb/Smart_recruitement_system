package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Resume;
import com.ats.recruitment.entity.ResumeParseStatus;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Public-safe resume metadata including structured screening insights,
 * omitting internal server filesystem paths and raw extracted text dumps.
 */
public record ResumeResponse(
        Long id,
        String fileName,
        Long fileSize,
        String contentType,
        boolean primary,
        LocalDateTime uploadedAt,
        ResumeParseStatus parseStatus,
        String parseMessage,
        List<String> parsedSkills,
        Integer detectedExperienceYears,
        String parsedEducation,
        String parsedCertifications,
        LocalDateTime parsedAt
) {
    public static ResumeResponse from(Resume resume) {
        List<String> skills = resume.getParsedSkills() == null || resume.getParsedSkills().isBlank()
                ? List.of()
                : Arrays.stream(resume.getParsedSkills().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        return new ResumeResponse(
                resume.getId(),
                resume.getFileName(),
                resume.getFileSize(),
                resume.getContentType(),
                resume.isPrimary(),
                resume.getUploadedAt(),
                resume.getParseStatus(),
                resume.getParseMessage(),
                skills,
                resume.getDetectedExperienceYears(),
                resume.getParsedEducation(),
                resume.getParsedCertifications(),
                resume.getParsedAt()
        );
    }
}
