package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Recruiter;

/**
 * Minimal recruiter selection item for Admin job assignment.
 */
public record RecruiterOption(
        Long recruiterId,
        String fullName,
        String email,
        String companyName
) {
    public static RecruiterOption from(Recruiter recruiter) {
        return new RecruiterOption(
                recruiter.getId(),
                recruiter.getUser().getFullName(),
                recruiter.getUser().getEmail(),
                recruiter.getCompany().getName()
        );
    }
}
