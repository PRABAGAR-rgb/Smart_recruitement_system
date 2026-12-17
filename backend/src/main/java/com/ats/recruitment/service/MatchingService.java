package com.ats.recruitment.service;

import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.CandidateSkill;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobSkill;
import com.ats.recruitment.entity.Resume;
import com.ats.recruitment.repository.CandidateSkillRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Computes transparent, decision-support-only candidate-to-job match scores strictly from
 * job-relevant skills, experience, and qualifications (excluding all protected/demographic traits).
 */
@Service
public class MatchingService {

    private static final List<String> QUALIFICATION_TERMS = List.of(
            "bachelor", "master", "b.tech", "m.tech", "degree", "phd", "mba",
            "computer science", "engineering", "certified", "certification",
            "aws", "azure", "gcp", "scrum", "pmp", "oracle", "kubernetes"
    );

    private final CandidateSkillRepository candidateSkillRepository;

    public MatchingService(CandidateSkillRepository candidateSkillRepository) {
        this.candidateSkillRepository = candidateSkillRepository;
    }

    public MatchResult evaluateMatch(Job job, Candidate candidate, Resume resume) {
        List<String> requiredSkills = job.getJobSkills().stream()
                .filter(JobSkill::isRequired)
                .map(js -> js.getSkill().getName())
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        Set<String> candidateSkillsLower = collectCandidateSkillsLower(candidate, resume);

        List<String> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        for (String req : requiredSkills) {
            if (candidateSkillsLower.contains(req.toLowerCase(Locale.ROOT))) {
                matchedSkills.add(req);
            } else {
                missingSkills.add(req);
            }
        }

        boolean hasRequiredSkills = !requiredSkills.isEmpty();
        double skillWeight = hasRequiredSkills ? 70.0 : 0.0;
        double experienceWeight = hasRequiredSkills ? 20.0 : 60.0;
        double qualificationWeight = hasRequiredSkills ? 10.0 : 40.0;

        double skillScore = hasRequiredSkills
                ? (matchedSkills.size() / (double) requiredSkills.size()) * skillWeight
                : 0.0;

        int profileExp = candidate.getYearsOfExperience() != null ? candidate.getYearsOfExperience() : 0;
        int parsedExp = resume != null && resume.getDetectedExperienceYears() != null
                ? resume.getDetectedExperienceYears()
                : 0;
        int effectiveExp = Math.max(profileExp, parsedExp);
        int minExp = job.getMinExperience() != null ? job.getMinExperience() : 0;

        double expRatio = minExp <= 0 ? 1.0 : Math.min(1.0, effectiveExp / (double) minExp);
        double experienceScore = expRatio * experienceWeight;
        String experienceSummary = minExp <= 0
                ? effectiveExp + " yrs experience (no minimum required)"
                : (effectiveExp >= minExp
                ? effectiveExp + " yrs meets " + minExp + "+ yrs requirement"
                : effectiveExp + " yrs vs " + minExp + "+ yrs required");

        QualificationEvaluation qualEval = evaluateQualifications(job, candidate, resume, qualificationWeight);

        double total = Math.min(100.0, Math.max(0.0, skillScore + experienceScore + qualEval.score()));
        BigDecimal percentage = BigDecimal.valueOf(total).setScale(2, RoundingMode.HALF_UP);

        String explanation = buildExplanation(
                requiredSkills, matchedSkills, missingSkills, experienceSummary, qualEval.summary()
        );

        return new MatchResult(
                percentage,
                matchedSkills,
                missingSkills,
                experienceSummary,
                qualEval.summary(),
                explanation
        );
    }

    private Set<String> collectCandidateSkillsLower(Candidate candidate, Resume resume) {
        Set<String> skills = new LinkedHashSet<>();
        for (CandidateSkill cs : candidateSkillRepository.findAllByCandidateIdOrderBySkillNameAsc(candidate.getId())) {
            if (cs.getSkill() != null && cs.getSkill().getName() != null) {
                skills.add(cs.getSkill().getName().trim().toLowerCase(Locale.ROOT));
            }
        }
        if (resume != null && resume.getParsedSkills() != null && !resume.getParsedSkills().isBlank()) {
            Arrays.stream(resume.getParsedSkills().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(s -> s.toLowerCase(Locale.ROOT))
                    .forEach(skills::add);
        }
        return skills;
    }

    private QualificationEvaluation evaluateQualifications(
            Job job,
            Candidate candidate,
            Resume resume,
            double weight
    ) {
        String jobDesc = job.getDescription() != null ? job.getDescription().toLowerCase(Locale.ROOT) : "";
        List<String> requestedTerms = QUALIFICATION_TERMS.stream()
                .filter(jobDesc::contains)
                .toList();

        String candidateQualText = String.join(" ",
                safeLower(candidate.getEducation()),
                safeLower(candidate.getCertifications()),
                safeLower(candidate.getHeadline()),
                safeLower(candidate.getSummary()),
                resume != null ? safeLower(resume.getParsedEducation()) : "",
                resume != null ? safeLower(resume.getParsedCertifications()) : ""
        );

        if (requestedTerms.isEmpty()) {
            boolean hasAnyQual = !safeLower(candidate.getEducation()).isBlank()
                    || !safeLower(candidate.getCertifications()).isBlank()
                    || (resume != null && (!safeLower(resume.getParsedEducation()).isBlank()
                    || !safeLower(resume.getParsedCertifications()).isBlank()));
            double score = hasAnyQual ? weight : weight * 0.5;
            String summary = hasAnyQual
                    ? "Education/certifications documented; no mandatory degree/cert terms specified in job"
                    : "No mandatory degree/certification terms specified in job";
            return new QualificationEvaluation(score, summary);
        }

        List<String> matchedTerms = requestedTerms.stream()
                .filter(candidateQualText::contains)
                .toList();
        List<String> missingTerms = requestedTerms.stream()
                .filter(t -> !candidateQualText.contains(t))
                .toList();

        double score = (matchedTerms.size() / (double) requestedTerms.size()) * weight;
        String summary;
        if (!matchedTerms.isEmpty() && missingTerms.isEmpty()) {
            summary = "Matched qualifications: " + String.join(", ", matchedTerms);
        } else if (!matchedTerms.isEmpty()) {
            summary = "Matched: " + String.join(", ", matchedTerms) + " | Missing: " + String.join(", ", missingTerms);
        } else {
            summary = "Missing qualification keywords: " + String.join(", ", missingTerms);
        }
        return new QualificationEvaluation(score, summary);
    }

    private static String buildExplanation(
            List<String> requiredSkills,
            List<String> matchedSkills,
            List<String> missingSkills,
            String experienceSummary,
            String qualificationSummary
    ) {
        List<String> parts = new ArrayList<>();
        if (!requiredSkills.isEmpty()) {
            parts.add("Skills: " + matchedSkills.size() + "/" + requiredSkills.size() + " matched"
                    + (missingSkills.isEmpty() ? "" : " (missing: " + String.join(", ", missingSkills) + ")"));
        } else {
            parts.add("Skills: no specific skills listed on job");
        }
        parts.add("Experience: " + experienceSummary);
        parts.add("Qualifications: " + qualificationSummary);
        return String.join(" | ", parts);
    }

    private static String safeLower(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private record QualificationEvaluation(double score, String summary) {
    }

    public record MatchResult(
            BigDecimal matchPercentage,
            List<String> matchedSkills,
            List<String> missingSkills,
            String experienceSummary,
            String qualificationSummary,
            String explanation
    ) {
    }
}
