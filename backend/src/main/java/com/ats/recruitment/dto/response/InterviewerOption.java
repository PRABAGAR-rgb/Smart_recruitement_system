package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;

/**
 * Staff member selectable as an interviewer.
 */
public record InterviewerOption(
        Long id,
        String fullName,
        String email,
        Role role
) {
    public static InterviewerOption from(User user) {
        return new InterviewerOption(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole()
        );
    }
}
