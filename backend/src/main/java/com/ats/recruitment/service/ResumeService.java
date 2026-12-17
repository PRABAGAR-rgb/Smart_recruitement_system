package com.ats.recruitment.service;

import com.ats.recruitment.config.UploadProperties;
import com.ats.recruitment.dto.response.ResumeResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.CandidateSkill;
import com.ats.recruitment.entity.Resume;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.Skill;
import com.ats.recruitment.entity.SkillSource;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CandidateSkillRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.InterviewRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.ResumeRepository;
import com.ats.recruitment.repository.SkillRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Handles private PDF resume uploads, replacements, PDFBox structured extraction,
 * and authorized downloads.
 */
@Service
public class ResumeService {

    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final UploadProperties uploadProperties;
    private final ResumeRepository resumeRepository;
    private final CandidateRepository candidateRepository;
    private final CandidateSkillRepository candidateSkillRepository;
    private final SkillRepository skillRepository;
    private final UserRepository userRepository;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final CompanyAdminRepository companyAdminRepository;
    private final RecruiterRepository recruiterRepository;
    private final ResumeParsingService resumeParsingService;

    public ResumeService(
            UploadProperties uploadProperties,
            ResumeRepository resumeRepository,
            CandidateRepository candidateRepository,
            CandidateSkillRepository candidateSkillRepository,
            SkillRepository skillRepository,
            UserRepository userRepository,
            ApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            CompanyAdminRepository companyAdminRepository,
            RecruiterRepository recruiterRepository,
            ResumeParsingService resumeParsingService
    ) {
        this.uploadProperties = uploadProperties;
        this.resumeRepository = resumeRepository;
        this.candidateRepository = candidateRepository;
        this.candidateSkillRepository = candidateSkillRepository;
        this.skillRepository = skillRepository;
        this.userRepository = userRepository;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.companyAdminRepository = companyAdminRepository;
        this.recruiterRepository = recruiterRepository;
        this.resumeParsingService = resumeParsingService;
    }

    @Transactional
    public List<ResumeResponse> listCandidateResumes(Long userId) {
        Candidate candidate = findOrCreateCandidate(userId);
        return resumeRepository.findAllByCandidateIdOrderByUploadedAtDesc(candidate.getId()).stream()
                .map(ResumeResponse::from)
                .toList();
    }

    @Transactional
    public ResumeResponse uploadResume(Long userId, MultipartFile file, boolean setAsPrimary) {
        byte[] pdfBytes = validateAndReadPdfBytes(file);
        Candidate candidate = findOrCreateCandidate(userId);

        String originalName = sanitizeFilename(file.getOriginalFilename());
        String relativePath = storeBytesToPrivateFolder(candidate.getId(), pdfBytes);

        List<Resume> existing = resumeRepository.findAllByCandidateIdOrderByUploadedAtDesc(candidate.getId());
        boolean shouldBePrimary = setAsPrimary || existing.isEmpty();
        if (shouldBePrimary) {
            existing.stream().filter(Resume::isPrimary).forEach(r -> {
                r.setPrimary(false);
                resumeRepository.save(r);
            });
        }

        Resume resume = new Resume();
        resume.setCandidate(candidate);
        resume.setFileName(originalName);
        resume.setStoredFilePath(relativePath);
        resume.setFileSize(file.getSize());
        resume.setContentType(PDF_CONTENT_TYPE);
        resume.setPrimary(shouldBePrimary);

        applyParsingResult(resume, candidate, pdfBytes);
        return ResumeResponse.from(resumeRepository.save(resume));
    }

    @Transactional
    public ResumeResponse replaceResume(Long userId, Long resumeId, MultipartFile file) {
        byte[] pdfBytes = validateAndReadPdfBytes(file);
        Candidate candidate = findOrCreateCandidate(userId);
        Resume resume = resumeRepository.findByIdAndCandidateId(resumeId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found."));

        Path oldFilePath = resolveStoredPath(resume.getStoredFilePath());
        String newRelativePath = storeBytesToPrivateFolder(candidate.getId(), pdfBytes);

        resume.setFileName(sanitizeFilename(file.getOriginalFilename()));
        resume.setStoredFilePath(newRelativePath);
        resume.setFileSize(file.getSize());
        resume.setContentType(PDF_CONTENT_TYPE);
        applyParsingResult(resume, candidate, pdfBytes);

        Resume saved = resumeRepository.save(resume);
        try {
            Files.deleteIfExists(oldFilePath);
        } catch (IOException ignored) {
            // Replacement file is active; old file cleanup failure is non-fatal
        }
        return ResumeResponse.from(saved);
    }

    @Transactional
    public ResumeResponse reparseResume(Long userId, Long resumeId) {
        Candidate candidate = findOrCreateCandidate(userId);
        Resume resume = resumeRepository.findByIdAndCandidateId(resumeId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found."));

        Path filePath = resolveStoredPath(resume.getStoredFilePath());
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new ResourceNotFoundException("Stored resume file could not be found.");
        }

        byte[] pdfBytes;
        try {
            pdfBytes = Files.readAllBytes(filePath);
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read stored resume file for parsing.");
        }

        applyParsingResult(resume, candidate, pdfBytes);
        return ResumeResponse.from(resumeRepository.save(resume));
    }

    @Transactional
    public ResumeResponse setPrimaryResume(Long userId, Long resumeId) {
        Candidate candidate = findOrCreateCandidate(userId);
        Resume target = resumeRepository.findByIdAndCandidateId(resumeId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found."));

        List<Resume> all = resumeRepository.findAllByCandidateIdOrderByUploadedAtDesc(candidate.getId());
        for (Resume item : all) {
            item.setPrimary(item.getId().equals(target.getId()));
        }
        resumeRepository.saveAll(all);
        return ResumeResponse.from(target);
    }

    @Transactional
    public void deleteResume(Long userId, Long resumeId) {
        Candidate candidate = findOrCreateCandidate(userId);
        Resume resume = resumeRepository.findByIdAndCandidateId(resumeId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found."));

        List<Application> linkedApps = applicationRepository.findAllByResumeId(resume.getId());
        for (Application app : linkedApps) {
            app.setResume(null);
        }
        applicationRepository.saveAll(linkedApps);

        Path filePath = resolveStoredPath(resume.getStoredFilePath());
        resumeRepository.delete(resume);
        try {
            Files.deleteIfExists(filePath);
        } catch (IOException ignored) {
            // DB record has been removed cleanly; leftover disk cleanup is non-fatal
        }
    }

    @Transactional(readOnly = true)
    public DownloadedResume loadResumeForDownload(Long resumeId, AuthenticatedUser currentUser) {
        Resume resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found."));

        boolean authorized = switch (currentUser.getRole()) {
            case SUPER_ADMIN, ADMIN -> true;
            case CANDIDATE -> resume.getCandidate().getUser().getId().equals(currentUser.getId());
            case COMPANY_ADMIN -> companyAdminRepository.findByUserId(currentUser.getId())
                    .map(admin -> applicationRepository.existsByResumeIdAndJobCompanyId(
                            resumeId, admin.getCompany().getId()
                    ))
                    .orElse(false);
            case RECRUITER -> recruiterRepository.findByUserId(currentUser.getId())
                    .map(recruiter -> applicationRepository.findAllByResumeId(resumeId).stream()
                            .anyMatch(app -> app.getJob().getCompany().getId().equals(recruiter.getCompany().getId())
                                    && JobService.isRecruiterAssignedToJob(app.getJob(), recruiter.getId())))
                    .orElse(false);
            case INTERVIEWER -> interviewRepository.existsByInterviewersUserIdAndApplicationResumeId(
                    currentUser.getId(), resumeId
            );
        };

        if (!authorized) {
            throw new ForbiddenException("You do not have permission to download this resume.");
        }

        Path filePath = resolveStoredPath(resume.getStoredFilePath());
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new ResourceNotFoundException("Stored resume file could not be found.");
        }

        try {
            Resource resource = new UrlResource(filePath.toUri());
            return new DownloadedResume(resource, resume.getFileName(), resume.getContentType());
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("Stored resume file could not be loaded.");
        }
    }

    public Candidate findOrCreateCandidate(Long userId) {
        return candidateRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .filter(u -> u.getRole() == Role.CANDIDATE)
                    .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found."));
            Candidate candidate = new Candidate();
            candidate.setUser(user);
            candidate.setYearsOfExperience(0);
            return candidateRepository.save(candidate);
        });
    }

    private void applyParsingResult(Resume resume, Candidate candidate, byte[] pdfBytes) {
        ResumeParsingService.ParsedResumeResult parsed = resumeParsingService.parsePdfBytes(pdfBytes);

        // Intentionally do not store raw extractedText dump unnecessarily
        resume.setExtractedText(null);
        resume.setParseStatus(parsed.status());
        resume.setParseMessage(parsed.message());
        resume.setParsedSkills(parsed.skills().isEmpty() ? null : String.join(", ", parsed.skills()));
        resume.setDetectedExperienceYears(parsed.experienceYears());
        resume.setParsedEducation(parsed.education());
        resume.setParsedCertifications(parsed.certifications());
        resume.setParsedAt(parsed.parsedAt());

        syncParsedSkillsToCandidate(candidate, parsed.skills());

        boolean candidateChanged = false;
        if ((candidate.getYearsOfExperience() == null || candidate.getYearsOfExperience() == 0)
                && parsed.experienceYears() != null && parsed.experienceYears() > 0) {
            candidate.setYearsOfExperience(parsed.experienceYears());
            candidateChanged = true;
        }
        if ((candidate.getEducation() == null || candidate.getEducation().isBlank())
                && parsed.education() != null) {
            candidate.setEducation(parsed.education());
            candidateChanged = true;
        }
        if ((candidate.getCertifications() == null || candidate.getCertifications().isBlank())
                && parsed.certifications() != null) {
            candidate.setCertifications(parsed.certifications());
            candidateChanged = true;
        }
        if (candidateChanged) {
            candidateRepository.save(candidate);
        }
    }

    private void syncParsedSkillsToCandidate(Candidate candidate, List<String> parsedSkills) {
        if (parsedSkills == null || parsedSkills.isEmpty()) {
            return;
        }
        Set<String> existingLower = new LinkedHashSet<>();
        for (CandidateSkill cs : candidateSkillRepository.findAllByCandidateIdOrderBySkillNameAsc(candidate.getId())) {
            existingLower.add(cs.getSkill().getName().trim().toLowerCase(Locale.ROOT));
        }

        for (String skillName : parsedSkills) {
            String key = skillName.trim().toLowerCase(Locale.ROOT);
            if (existingLower.contains(key)) {
                continue;
            }
            Skill skill = skillRepository.findByNameIgnoreCase(skillName.trim())
                    .orElseGet(() -> {
                        Skill created = new Skill();
                        created.setName(skillName.trim());
                        created.setCategory("GENERAL");
                        return skillRepository.save(created);
                    });
            CandidateSkill link = new CandidateSkill();
            link.setCandidate(candidate);
            link.setSkill(skill);
            link.setSource(SkillSource.RESUME_PARSED);
            candidateSkillRepository.save(link);
            existingLower.add(key);
        }
    }

    private byte[] validateAndReadPdfBytes(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a PDF resume file to upload.");
        }
        if (file.getSize() > uploadProperties.getMaxSizeBytes()) {
            long maxMb = Math.max(1L, uploadProperties.getMaxSizeBytes() / (1024L * 1024L));
            throw new BadRequestException("Resume file exceeds the maximum allowed size of " + maxMb + " MB.");
        }

        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.trim().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new BadRequestException("Only PDF (.pdf) resume files are allowed.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !PDF_CONTENT_TYPE.equalsIgnoreCase(contentType.trim())) {
            throw new BadRequestException("Invalid file content type. Only application/pdf is supported.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Could not read uploaded resume file.");
        }

        if (bytes.length < PDF_MAGIC.length) {
            throw new BadRequestException("Uploaded file is not a valid PDF document.");
        }
        for (int i = 0; i < PDF_MAGIC.length; i++) {
            if (bytes[i] != PDF_MAGIC[i]) {
                throw new BadRequestException("Uploaded file does not have a valid PDF signature.");
            }
        }
        return bytes;
    }

    private String storeBytesToPrivateFolder(Long candidateId, byte[] pdfBytes) {
        Path uploadRoot = getNormalizedUploadRoot();
        Path candidateDir = uploadRoot.resolve("candidate-" + candidateId).normalize();
        if (!candidateDir.startsWith(uploadRoot)) {
            throw new BadRequestException("Invalid storage path.");
        }

        String storedFileName = UUID.randomUUID() + ".pdf";
        Path targetPath = candidateDir.resolve(storedFileName).normalize();
        if (!targetPath.startsWith(candidateDir)) {
            throw new BadRequestException("Invalid target resume path.");
        }

        try {
            Files.createDirectories(candidateDir);
            Files.write(targetPath, pdfBytes);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store uploaded resume file.", ex);
        }
        return uploadRoot.relativize(targetPath).toString().replace('\\', '/');
    }

    private Path getNormalizedUploadRoot() {
        return Paths.get(uploadProperties.getDir()).toAbsolutePath().normalize();
    }

    private Path resolveStoredPath(String relativePath) {
        Path uploadRoot = getNormalizedUploadRoot();
        Path resolved = uploadRoot.resolve(relativePath).normalize();
        if (!resolved.startsWith(uploadRoot)) {
            throw new ForbiddenException("Invalid resume storage path.");
        }
        return resolved;
    }

    private static String sanitizeFilename(String raw) {
        String name = raw == null ? "resume.pdf" : Paths.get(raw).getFileName().toString().trim();
        String sanitized = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (sanitized.isEmpty() || !sanitized.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            sanitized = "resume.pdf";
        }
        return sanitized.length() > 255 ? sanitized.substring(sanitized.length() - 255) : sanitized;
    }

    public record DownloadedResume(Resource resource, String fileName, String contentType) {
    }
}
