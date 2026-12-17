package com.ats.recruitment.service;

import com.ats.recruitment.config.UploadProperties;
import com.ats.recruitment.dto.request.UpdateCandidateProfileRequest;
import com.ats.recruitment.dto.request.UpdateInterviewerProfileRequest;
import com.ats.recruitment.dto.request.UpdateRecruiterProfileRequest;
import com.ats.recruitment.dto.response.CandidateProfileResponse;
import com.ats.recruitment.dto.response.InterviewerProfileResponse;
import com.ats.recruitment.dto.response.RecruiterProfileResponse;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.CandidateSkill;
import com.ats.recruitment.entity.Interviewer;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.Skill;
import com.ats.recruitment.entity.SkillSource;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CandidateSkillRepository;
import com.ats.recruitment.repository.InterviewerRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.SkillRepository;
import com.ats.recruitment.repository.UserRepository;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Manages role-specific profiles for authenticated Candidates and Recruiters.
 */
@Service
public class ProfileService {

    private static final long MAX_PROFILE_PICTURE_BYTES = 2_097_152L;

    private final UserRepository userRepository;
    private final CandidateRepository candidateRepository;
    private final CandidateSkillRepository candidateSkillRepository;
    private final SkillRepository skillRepository;
    private final RecruiterRepository recruiterRepository;
    private final InterviewerRepository interviewerRepository;
    private final UploadProperties uploadProperties;

    public ProfileService(
            UserRepository userRepository,
            CandidateRepository candidateRepository,
            CandidateSkillRepository candidateSkillRepository,
            SkillRepository skillRepository,
            RecruiterRepository recruiterRepository,
            InterviewerRepository interviewerRepository,
            UploadProperties uploadProperties
    ) {
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.candidateSkillRepository = candidateSkillRepository;
        this.skillRepository = skillRepository;
        this.recruiterRepository = recruiterRepository;
        this.interviewerRepository = interviewerRepository;
        this.uploadProperties = uploadProperties;
    }

    @Transactional
    public CandidateProfileResponse getCandidateProfile(Long userId) {
        Candidate candidate = findOrCreateCandidate(userId);
        return toCandidateProfileResponse(candidate);
    }

    @Transactional
    public CandidateProfileResponse updateCandidateProfile(Long userId, UpdateCandidateProfileRequest request) {
        Candidate candidate = findOrCreateCandidate(userId);
        candidate.getUser().setFullName(request.fullName().trim());
        candidate.setPhone(trimToNull(request.phone()));
        candidate.setLocation(trimToNull(request.location()));
        candidate.setHeadline(trimToNull(request.headline()));
        candidate.setSummary(trimToNull(request.summary()));
        candidate.setYearsOfExperience(request.yearsOfExperience() != null ? request.yearsOfExperience() : 0);
        candidate.setEducation(trimToNull(request.education()));
        candidate.setCertifications(trimToNull(request.certifications()));
        candidate.setLinkedinUrl(trimToNull(request.linkedinUrl()));
        candidate.setPortfolioUrl(trimToNull(request.portfolioUrl()));

        userRepository.save(candidate.getUser());
        Candidate saved = candidateRepository.save(candidate);

        if (request.skills() != null) {
            syncCandidateManualSkills(saved, request.skills());
        }

        return toCandidateProfileResponse(saved);
    }

    @Transactional
    public CandidateProfileResponse uploadCandidateProfilePicture(Long userId, MultipartFile file) {
        Candidate candidate = findOrCreateCandidate(userId);
        StoredPicture stored = storeProfilePicture("candidate", candidate.getId(), candidate.getProfilePicturePath(), file);
        candidate.setProfilePicturePath(stored.path());
        candidate.setProfilePictureContentType(stored.contentType());
        Candidate saved = candidateRepository.save(candidate);
        return toCandidateProfileResponse(saved);
    }

    @Transactional
    public CandidateProfileResponse deleteCandidateProfilePicture(Long userId) {
        Candidate candidate = findOrCreateCandidate(userId);
        deleteStoredPictureFile(candidate.getProfilePicturePath());
        candidate.setProfilePicturePath(null);
        candidate.setProfilePictureContentType(null);
        Candidate saved = candidateRepository.save(candidate);
        return toCandidateProfileResponse(saved);
    }

    @Transactional(readOnly = true)
    public LoadedPicture getCandidateProfilePicture(Long userId) {
        Candidate candidate = findOrCreateCandidate(userId);
        return loadStoredPicture(candidate.getProfilePicturePath(), candidate.getProfilePictureContentType());
    }

    @Transactional(readOnly = true)
    public RecruiterProfileResponse getRecruiterProfile(Long userId) {
        Recruiter recruiter = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
        return toRecruiterProfileResponse(recruiter);
    }

    @Transactional
    public RecruiterProfileResponse updateRecruiterProfile(Long userId, UpdateRecruiterProfileRequest request) {
        Recruiter recruiter = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));

        recruiter.getUser().setFullName(request.fullName().trim());
        recruiter.setJobTitle(trimToNull(request.jobTitle()));
        recruiter.setPhone(trimToNull(request.phone()));
        recruiter.setDepartment(trimToNull(request.department()));

        userRepository.save(recruiter.getUser());
        Recruiter saved = recruiterRepository.save(recruiter);
        return toRecruiterProfileResponse(saved);
    }

    @Transactional
    public RecruiterProfileResponse uploadRecruiterProfilePicture(Long userId, MultipartFile file) {
        Recruiter recruiter = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
        StoredPicture stored = storeProfilePicture("recruiter", recruiter.getId(), recruiter.getProfilePicturePath(), file);
        recruiter.setProfilePicturePath(stored.path());
        recruiter.setProfilePictureContentType(stored.contentType());
        Recruiter saved = recruiterRepository.save(recruiter);
        return toRecruiterProfileResponse(saved);
    }

    @Transactional
    public RecruiterProfileResponse deleteRecruiterProfilePicture(Long userId) {
        Recruiter recruiter = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
        deleteStoredPictureFile(recruiter.getProfilePicturePath());
        recruiter.setProfilePicturePath(null);
        recruiter.setProfilePictureContentType(null);
        Recruiter saved = recruiterRepository.save(recruiter);
        return toRecruiterProfileResponse(saved);
    }

    @Transactional(readOnly = true)
    public LoadedPicture getRecruiterProfilePicture(Long userId) {
        Recruiter recruiter = recruiterRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter profile not found."));
        return loadStoredPicture(recruiter.getProfilePicturePath(), recruiter.getProfilePictureContentType());
    }

    @Transactional
    public InterviewerProfileResponse getInterviewerProfile(Long userId) {
        Interviewer interviewer = findOrCreateInterviewer(userId);
        return toInterviewerProfileResponse(interviewer);
    }

    @Transactional
    public InterviewerProfileResponse updateInterviewerProfile(Long userId, UpdateInterviewerProfileRequest request) {
        Interviewer interviewer = findOrCreateInterviewer(userId);
        interviewer.getUser().setFullName(request.fullName().trim());
        interviewer.setPhone(trimToNull(request.phone()));
        interviewer.setDesignation(trimToNull(request.designation()));
        interviewer.setDepartment(trimToNull(request.department()));
        interviewer.setSpecialization(trimToNull(request.specialization()));
        interviewer.setYearsOfExperience(request.yearsOfExperience() != null ? request.yearsOfExperience() : 0);
        interviewer.setBio(trimToNull(request.bio()));

        userRepository.save(interviewer.getUser());
        Interviewer saved = interviewerRepository.save(interviewer);
        return toInterviewerProfileResponse(saved);
    }

    @Transactional
    public InterviewerProfileResponse uploadInterviewerProfilePicture(Long userId, MultipartFile file) {
        Interviewer interviewer = findOrCreateInterviewer(userId);
        StoredPicture stored = storeProfilePicture("interviewer", interviewer.getId(), interviewer.getProfilePicturePath(), file);
        interviewer.setProfilePicturePath(stored.path());
        interviewer.setProfilePictureContentType(stored.contentType());
        Interviewer saved = interviewerRepository.save(interviewer);
        return toInterviewerProfileResponse(saved);
    }

    @Transactional
    public InterviewerProfileResponse deleteInterviewerProfilePicture(Long userId) {
        Interviewer interviewer = findOrCreateInterviewer(userId);
        deleteStoredPictureFile(interviewer.getProfilePicturePath());
        interviewer.setProfilePicturePath(null);
        interviewer.setProfilePictureContentType(null);
        Interviewer saved = interviewerRepository.save(interviewer);
        return toInterviewerProfileResponse(saved);
    }

    @Transactional(readOnly = true)
    public LoadedPicture getInterviewerProfilePicture(Long userId) {
        Interviewer interviewer = findOrCreateInterviewer(userId);
        return loadStoredPicture(interviewer.getProfilePicturePath(), interviewer.getProfilePictureContentType());
    }

    private void syncCandidateManualSkills(Candidate candidate, List<String> rawSkills) {
        List<CandidateSkill> existing = candidateSkillRepository.findAllByCandidateIdOrderBySkillNameAsc(candidate.getId());
        Map<String, CandidateSkill> existingByLower = new LinkedHashMap<>();
        for (CandidateSkill cs : existing) {
            existingByLower.put(cs.getSkill().getName().trim().toLowerCase(Locale.ROOT), cs);
        }

        Map<String, String> desiredByLower = new LinkedHashMap<>();
        for (String raw : rawSkills) {
            if (raw == null) continue;
            String trimmed = raw.trim();
            if (!trimmed.isEmpty()) {
                desiredByLower.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
            }
        }

        // Remove skills that the candidate explicitly deleted from their profile
        for (CandidateSkill cs : existing) {
            String key = cs.getSkill().getName().trim().toLowerCase(Locale.ROOT);
            if (!desiredByLower.containsKey(key)) {
                candidateSkillRepository.delete(cs);
            }
        }

        // Add newly added skills as MANUAL (preserve source if already present)
        for (Map.Entry<String, String> entry : desiredByLower.entrySet()) {
            if (!existingByLower.containsKey(entry.getKey())) {
                Skill skill = skillRepository.findByNameIgnoreCase(entry.getValue())
                        .orElseGet(() -> {
                            Skill created = new Skill();
                            created.setName(entry.getValue());
                            created.setCategory("GENERAL");
                            return skillRepository.save(created);
                        });
                CandidateSkill link = new CandidateSkill();
                link.setCandidate(candidate);
                link.setSkill(skill);
                link.setSource(SkillSource.MANUAL);
                candidateSkillRepository.save(link);
            }
        }
    }

    private Candidate findOrCreateCandidate(Long userId) {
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

    private CandidateProfileResponse toCandidateProfileResponse(Candidate candidate) {
        List<CandidateSkill> skills = candidateSkillRepository.findAllByCandidateIdOrderBySkillNameAsc(candidate.getId());
        return CandidateProfileResponse.from(
                candidate,
                skills,
                buildProfilePictureDataUri(candidate.getProfilePicturePath(), candidate.getProfilePictureContentType())
        );
    }

    private RecruiterProfileResponse toRecruiterProfileResponse(Recruiter recruiter) {
        return RecruiterProfileResponse.from(
                recruiter,
                buildProfilePictureDataUri(recruiter.getProfilePicturePath(), recruiter.getProfilePictureContentType())
        );
    }

    private Interviewer findOrCreateInterviewer(Long userId) {
        return interviewerRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .filter(u -> u.getRole() == Role.INTERVIEWER)
                    .orElseThrow(() -> new ResourceNotFoundException("Interviewer profile not found."));
            Interviewer interviewer = new Interviewer();
            interviewer.setUser(user);
            interviewer.setYearsOfExperience(0);
            return interviewerRepository.save(interviewer);
        });
    }

    private InterviewerProfileResponse toInterviewerProfileResponse(Interviewer interviewer) {
        return InterviewerProfileResponse.from(
                interviewer,
                buildProfilePictureDataUri(interviewer.getProfilePicturePath(), interviewer.getProfilePictureContentType())
        );
    }

    private StoredPicture storeProfilePicture(String ownerType, Long ownerId, String existingPath, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a PNG, JPEG, or WebP image file.");
        }
        if (file.getSize() > MAX_PROFILE_PICTURE_BYTES) {
            throw new BadRequestException("Profile picture must not exceed 2 MB.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read the uploaded image file.");
        }

        ImageFormat format = detectImageFormat(bytes);
        if (format == null) {
            throw new BadRequestException("Only PNG, JPEG, or WebP images are supported.");
        }

        deleteStoredPictureFile(existingPath);

        String relativeFileName = ownerType + "-" + ownerId + "-" + UUID.randomUUID() + format.extension();
        Path targetPath = resolvePicturePath(relativeFileName);
        try {
            Files.createDirectories(targetPath.getParent());
            Files.write(targetPath, bytes);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store profile picture.", ex);
        }
        return new StoredPicture(relativeFileName, format.contentType());
    }

    private LoadedPicture loadStoredPicture(String rawStoredPath, String rawContentType) {
        String storedPath = trimToNull(rawStoredPath);
        String contentType = trimToNull(rawContentType);
        if (storedPath == null || contentType == null) {
            throw new ResourceNotFoundException("Profile picture not found.");
        }
        try {
            Path filePath = resolvePicturePath(storedPath);
            if (!Files.isRegularFile(filePath)) {
                throw new ResourceNotFoundException("Profile picture not found.");
            }
            byte[] bytes = Files.readAllBytes(filePath);
            if (bytes.length == 0) {
                throw new ResourceNotFoundException("Profile picture not found.");
            }
            return new LoadedPicture(bytes, MediaType.parseMediaType(contentType));
        } catch (IOException ex) {
            throw new ResourceNotFoundException("Profile picture not found.");
        }
    }

    private String buildProfilePictureDataUri(String rawStoredPath, String rawContentType) {
        String storedPath = trimToNull(rawStoredPath);
        String contentType = trimToNull(rawContentType);
        if (storedPath == null || contentType == null) {
            return null;
        }
        try {
            Path filePath = resolvePicturePath(storedPath);
            if (!Files.isRegularFile(filePath)) {
                return null;
            }
            byte[] bytes = Files.readAllBytes(filePath);
            if (bytes.length == 0) {
                return null;
            }
            return "data:" + contentType + ";base64," + Base64.getEncoder().encodeToString(bytes);
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }

    private void deleteStoredPictureFile(String storedPath) {
        String cleanPath = trimToNull(storedPath);
        if (cleanPath == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolvePicturePath(cleanPath));
        } catch (IOException | RuntimeException ignored) {
            // Non-fatal if an orphaned file was already removed externally.
        }
    }

    private Path getProfilePicturesRoot() {
        Path uploadRoot = Paths.get(uploadProperties.getDir()).toAbsolutePath().normalize();
        Path parent = uploadRoot.getParent();
        return (parent != null ? parent : uploadRoot).resolve("profile-pictures").normalize();
    }

    private Path resolvePicturePath(String fileName) {
        Path root = getProfilePicturesRoot();
        Path resolved = root.resolve(fileName).normalize();
        if (!resolved.startsWith(root)) {
            throw new BadRequestException("Invalid profile picture path.");
        }
        return resolved;
    }

    private static ImageFormat detectImageFormat(byte[] bytes) {
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return new ImageFormat("image/png", ".png");
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return new ImageFormat("image/jpeg", ".jpg");
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return new ImageFormat("image/webp", ".webp");
        }
        return null;
    }

    private record ImageFormat(String contentType, String extension) {
    }

    private record StoredPicture(String path, String contentType) {
    }

    public record LoadedPicture(byte[] bytes, MediaType mediaType) {
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
