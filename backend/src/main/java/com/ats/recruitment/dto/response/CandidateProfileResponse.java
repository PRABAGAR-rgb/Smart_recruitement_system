package com.ats.recruitment.dto.response;

import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.CandidateSkill;
import com.ats.recruitment.entity.SkillSource;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Candidate profile response combining user identity, qualifications, and skills.
 */
public record CandidateProfileResponse(
        Long userId,
        Long candidateId,
        String fullName,
        String email,
        String phone,
        String location,
        String headline,
        String summary,
        Integer yearsOfExperience,
        String education,
        String certifications,
        List<CandidateSkillItem> skills,
        String linkedinUrl,
        String portfolioUrl,
        String profilePicture,
        LocalDateTime updatedAt
) {
    public record CandidateSkillItem(
            String name,
            SkillSource source
    ) {
        public static CandidateSkillItem from(CandidateSkill cs) {
            return new CandidateSkillItem(cs.getSkill().getName(), cs.getSource());
        }
    }

    public static CandidateProfileResponse from(Candidate candidate, List<CandidateSkill> candidateSkills) {
        return from(candidate, candidateSkills, null);
    }

    public static CandidateProfileResponse from(
            Candidate candidate,
            List<CandidateSkill> candidateSkills,
            String profilePicture
    ) {
        return new CandidateProfileResponse(
                candidate.getUser().getId(),
                candidate.getId(),
                candidate.getUser().getFullName(),
                candidate.getUser().getEmail(),
                candidate.getPhone(),
                candidate.getLocation(),
                candidate.getHeadline(),
                candidate.getSummary(),
                candidate.getYearsOfExperience(),
                candidate.getEducation(),
                candidate.getCertifications(),
                candidateSkills.stream().map(CandidateSkillItem::from).toList(),
                candidate.getLinkedinUrl(),
                candidate.getPortfolioUrl(),
                profilePicture,
                candidate.getUpdatedAt()
        );
    }
}
