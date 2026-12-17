package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;

import java.time.LocalDateTime;

/**
 * Detailed administrative user view omitting credentials and secrets.
 */
public record AdminUserDetailResponse(
        Long id,
        String fullName,
        String email,
        Role role,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String companyName,
        String jobTitle,
        String department,
        String phone,
        String location
) {
    public static AdminUserDetailResponse from(
            User user,
            Recruiter recruiter,
            CompanyAdmin companyAdmin,
            Candidate candidate
    ) {
        String companyName = recruiter != null && recruiter.getCompany() != null
                ? recruiter.getCompany().getName()
                : (companyAdmin != null && companyAdmin.getCompany() != null
                ? companyAdmin.getCompany().getName()
                : null);
        String jobTitle = recruiter != null
                ? recruiter.getJobTitle()
                : (companyAdmin != null ? companyAdmin.getJobTitle() : (candidate != null ? candidate.getHeadline() : null));
        String phone = recruiter != null
                ? recruiter.getPhone()
                : (companyAdmin != null ? companyAdmin.getPhone() : (candidate != null ? candidate.getPhone() : null));
        return new AdminUserDetailResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                companyName,
                jobTitle,
                recruiter != null ? recruiter.getDepartment() : null,
                phone,
                candidate != null ? candidate.getLocation() : null
        );
    }
}
