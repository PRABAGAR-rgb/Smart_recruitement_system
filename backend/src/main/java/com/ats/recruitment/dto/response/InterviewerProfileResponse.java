package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Interviewer;

import java.time.LocalDateTime;

/**
 * Interviewer profile response combining user identity, role metadata, and avatar.
 */
public record InterviewerProfileResponse(
        Long userId,
        Long interviewerId,
        String fullName,
        String email,
        String phone,
        String designation,
        String department,
        String specialization,
        Integer yearsOfExperience,
        String bio,
        String profilePicture,
        LocalDateTime updatedAt
) {
    public static InterviewerProfileResponse from(Interviewer interviewer, String profilePicture) {
        return new InterviewerProfileResponse(
                interviewer.getUser().getId(),
                interviewer.getId(),
                interviewer.getUser().getFullName(),
                interviewer.getUser().getEmail(),
                interviewer.getPhone(),
                interviewer.getDesignation(),
                interviewer.getDepartment(),
                interviewer.getSpecialization(),
                interviewer.getYearsOfExperience(),
                interviewer.getBio(),
                profilePicture,
                interviewer.getUpdatedAt()
        );
    }
}
