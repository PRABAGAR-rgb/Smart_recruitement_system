package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;

import java.time.LocalDateTime;

/**
 * Public-safe user projection omitting sensitive credentials.
 */
public record UserSummary(
        Long id,
        String fullName,
        String username,
        String email,
        Role role,
        boolean active,
        LocalDateTime createdAt
) {
    public static UserSummary from(User user) {
        return new UserSummary(
                user.getId(),
                user.getFullName(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt()
        );
    }
}
