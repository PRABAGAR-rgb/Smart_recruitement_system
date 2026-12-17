package com.ats.recruitment.service;

import com.ats.recruitment.entity.ResumeParseStatus;
import com.ats.recruitment.entity.Skill;
import com.ats.recruitment.repository.SkillRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts structured screening metadata (skills, experience, education, certifications)
 * from uploaded PDF resumes in memory using Apache PDFBox without logging raw resume content.
 */
@Service
public class ResumeParsingService {

    private static final Logger log = LoggerFactory.getLogger(ResumeParsingService.class);

    private static final List<String> DEFAULT_SKILLS = List.of(
            "Java", "Spring Boot", "Spring Security", "Hibernate", "JPA",
            "JavaScript", "TypeScript", "React", "React.js", "Next.js", "Angular", "Vue",
            "Node.js", "Express", "Python", "Django", "Flask", "FastAPI",
            "C", "C++", "C#", ".NET", "Go", "Rust", "Kotlin", "Swift", "PHP", "Ruby",
            "MySQL", "PostgreSQL", "Oracle", "MongoDB", "Redis", "SQL", "NoSQL",
            "Docker", "Kubernetes", "AWS", "Azure", "Google Cloud", "GCP", "Terraform",
            "Linux", "Git", "CI/CD", "Jenkins", "GitHub Actions", "Maven", "Gradle",
            "REST API", "GraphQL", "Microservices", "Kafka", "RabbitMQ",
            "HTML", "CSS", "Tailwind CSS", "Bootstrap",
            "JUnit", "Mockito", "Selenium", "Cypress", "Playwright",
            "Machine Learning", "Data Analysis", "Pandas", "TensorFlow", "PyTorch",
            "Figma", "Design Systems", "UI/UX", "Agile", "Scrum", "Jira"
    );

    private static final Pattern EXPERIENCE_PATTERN = Pattern.compile(
            "(?i)(?:over|more than|around|approx\\.?|minimum)?\\s*(\\d{1,2})\\s*\\+?\\s*(?:years?|yrs?)\\s*(?:of)?\\s*(?:experience|exp\\b|working)?"
    );

    private static final List<String> EDUCATION_KEYWORDS = List.of(
            "bachelor", "master", "b.tech", "b.e.", "m.tech", "m.s.", "b.sc", "m.sc",
            "bca", "mca", "mba", "ph.d", "phd", "b.s.", "computer science", "university",
            "institute of technology", "college of engineering", "diploma"
    );

    private static final List<String> CERTIFICATION_KEYWORDS = List.of(
            "certified", "certification", "certificate", "aws certified", "azure certified",
            "google cloud certified", "oracle certified", "cka", "ckad", "pmp", "scrum master",
            "csm", "cissp", "comptia", "ccna", "istqb"
    );

    private final SkillRepository skillRepository;

    public ResumeParsingService(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    public ParsedResumeResult parsePdfBytes(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            return ParsedResumeResult.failed("Uploaded PDF file is empty and could not be parsed.");
        }

        String rawText;
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            if (document.isEncrypted()) {
                return ParsedResumeResult.failed(
                        "Uploaded PDF is password-protected. You can upload an unlocked PDF or edit your profile manually."
                );
            }
            PDFTextStripper stripper = new PDFTextStripper();
            rawText = stripper.getText(document);
        } catch (Exception ex) {
            // Never log resume text; log only exception type for operational diagnostics
            log.warn("Resume PDF text extraction failed ({})", ex.getClass().getSimpleName());
            return ParsedResumeResult.failed(
                    "Unable to extract text from this PDF. The file is saved, and you can update your profile and skills manually."
            );
        }

        if (rawText == null || rawText.trim().length() < 15) {
            return new ParsedResumeResult(
                    ResumeParseStatus.PARTIAL,
                    "No selectable text was found in this PDF (it may be a scanned image). Please review and complete your profile manually.",
                    List.of(),
                    null,
                    null,
                    null,
                    LocalDateTime.now()
            );
        }

        List<String> skills = extractSkills(rawText);
        Integer experienceYears = extractExperienceYears(rawText);
        String education = extractSectionMatches(rawText, EDUCATION_KEYWORDS, 4);
        String certifications = extractSectionMatches(rawText, CERTIFICATION_KEYWORDS, 5);

        boolean foundAny = !skills.isEmpty() || experienceYears != null || education != null || certifications != null;
        ResumeParseStatus status = foundAny ? ResumeParseStatus.PARSED : ResumeParseStatus.PARTIAL;
        String message = foundAny
                ? "Resume parsed successfully. Review detected skills and profile details for accuracy."
                : "PDF text was read, but no structured skills or qualifications were matched automatically. Please add skills manually.";

        return new ParsedResumeResult(
                status,
                message,
                skills,
                experienceYears,
                education,
                certifications,
                LocalDateTime.now()
        );
    }

    private List<String> extractSkills(String text) {
        Map<String, String> catalog = new LinkedHashMap<>();
        for (String s : DEFAULT_SKILLS) {
            catalog.putIfAbsent(s.toLowerCase(Locale.ROOT), s);
        }
        for (Skill dbSkill : skillRepository.findAll()) {
            if (dbSkill.getName() != null && !dbSkill.getName().isBlank()) {
                catalog.putIfAbsent(dbSkill.getName().trim().toLowerCase(Locale.ROOT), dbSkill.getName().trim());
            }
        }

        Set<String> matched = new LinkedHashSet<>();
        for (String skill : catalog.values()) {
            Pattern pattern = Pattern.compile(
                    "(?<![A-Za-z0-9_+#.])" + Pattern.quote(skill) + "(?![A-Za-z0-9_+#])",
                    Pattern.CASE_INSENSITIVE
            );
            if (pattern.matcher(text).find()) {
                matched.add(skill);
            }
        }
        return new ArrayList<>(matched);
    }

    private Integer extractExperienceYears(String text) {
        Matcher matcher = EXPERIENCE_PATTERN.matcher(text);
        Integer maxYears = null;
        while (matcher.find()) {
            try {
                int years = Integer.parseInt(matcher.group(1));
                if (years >= 0 && years <= 50) {
                    if (maxYears == null || years > maxYears) {
                        maxYears = years;
                    }
                }
            } catch (NumberFormatException ignored) {
                // Skip non-numeric matches
            }
        }
        return maxYears;
    }

    private String extractSectionMatches(String text, List<String> keywords, int maxLines) {
        List<String> lines = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String rawLine : text.split("\\R")) {
            String line = rawLine.trim().replaceAll("\\s+", " ");
            if (line.length() < 4 || line.length() > 220) {
                continue;
            }
            String lower = line.toLowerCase(Locale.ROOT);
            boolean matches = keywords.stream().anyMatch(lower::contains);
            if (matches && seen.add(lower)) {
                lines.add(line);
                if (lines.size() >= maxLines) {
                    break;
                }
            }
        }
        if (lines.isEmpty()) {
            return null;
        }
        String joined = String.join("; ", lines);
        return joined.length() > 1000 ? joined.substring(0, 1000) : joined;
    }

    public record ParsedResumeResult(
            ResumeParseStatus status,
            String message,
            List<String> skills,
            Integer experienceYears,
            String education,
            String certifications,
            LocalDateTime parsedAt
    ) {
        public static ParsedResumeResult failed(String message) {
            return new ParsedResumeResult(
                    ResumeParseStatus.FAILED,
                    message,
                    List.of(),
                    null,
                    null,
                    null,
                    LocalDateTime.now()
            );
        }
    }
}
