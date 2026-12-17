package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Recruiter;

import java.time.LocalDateTime;

/**
 * Recruiter profile response combining user identity, recruiter metadata, and company details.
 */
public record RecruiterProfileResponse(
        Long userId,
        Long recruiterId,
        String fullName,
        String email,
        String jobTitle,
        String phone,
        String department,
        CompanySummary company,
        String profilePicture,
        LocalDateTime updatedAt
) {
    public static RecruiterProfileResponse from(Recruiter recruiter) {
        return from(recruiter, null);
    }

    public static RecruiterProfileResponse from(Recruiter recruiter, String profilePicture) {
        return new RecruiterProfileResponse(
                recruiter.getUser().getId(),
                recruiter.getId(),
                recruiter.getUser().getFullName(),
                recruiter.getUser().getEmail(),
                recruiter.getJobTitle(),
                recruiter.getPhone(),
                recruiter.getDepartment(),
                CompanySummary.from(recruiter.getCompany()),
                profilePicture,
                recruiter.getUpdatedAt()
        );
    }
}
