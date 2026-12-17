package com.ats.recruitment.service;

import com.ats.recruitment.dto.response.SavedJobResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobModerationStatus;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.SavedJob;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.SavedJobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Manages candidate-bookmarked published job openings scoped strictly to the signed-in candidate.
 */
@Service
public class SavedJobService {

    private final SavedJobRepository savedJobRepository;
    private final JobRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final ResumeService resumeService;

    public SavedJobService(
            SavedJobRepository savedJobRepository,
            JobRepository jobRepository,
            ApplicationRepository applicationRepository,
            ResumeService resumeService
    ) {
        this.savedJobRepository = savedJobRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.resumeService = resumeService;
    }

    @Transactional(readOnly = true)
    public List<SavedJobResponse> listSavedJobs(Long userId) {
        Candidate candidate = resumeService.findOrCreateCandidate(userId);
        Map<Long, Application> appsByJobId = applicationRepository
                .findAllByCandidateIdOrderByAppliedAtDesc(candidate.getId())
                .stream()
                .collect(Collectors.toMap(
                        app -> app.getJob().getId(),
                        Function.identity(),
                        (first, second) -> first
                ));
        return savedJobRepository.findAllByCandidateIdOrderByCreatedAtDesc(candidate.getId()).stream()
                .map(saved -> SavedJobResponse.from(saved, appsByJobId.get(saved.getJob().getId())))
                .toList();
    }

    @Transactional
    public SavedJobResponse saveJob(Long userId, Long jobId) {
        Candidate candidate = resumeService.findOrCreateCandidate(userId);
        Job job = jobRepository.findWithDetailsById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job opening not found."));
        if (!isPubliclyVisibleOpenJob(job)
                || (job.getApplicationDeadline() != null && job.getApplicationDeadline().isBefore(LocalDate.now()))) {
            throw new BadRequestException("Only active, published job openings can be saved.");
        }

        SavedJob saved = savedJobRepository.findByCandidateIdAndJobId(candidate.getId(), jobId)
                .orElseGet(() -> {
                    SavedJob bookmark = new SavedJob();
                    bookmark.setCandidate(candidate);
                    bookmark.setJob(job);
                    return savedJobRepository.save(bookmark);
                });
        Application existingApp = applicationRepository
                .findAllByCandidateIdOrderByAppliedAtDesc(candidate.getId())
                .stream()
                .filter(app -> app.getJob().getId().equals(jobId))
                .findFirst()
                .orElse(null);
        return SavedJobResponse.from(saved, existingApp);
    }

    @Transactional
    public void removeSavedJob(Long userId, Long jobId) {
        Candidate candidate = resumeService.findOrCreateCandidate(userId);
        savedJobRepository.deleteByCandidateIdAndJobId(candidate.getId(), jobId);
    }

    private static boolean isPubliclyVisibleOpenJob(Job job) {
        return job.getStatus() == JobStatus.OPEN
                && job.getCompany().isActive()
                && job.getCompany().getApprovalStatus() == CompanyApprovalStatus.APPROVED
                && job.getModerationStatus() != JobModerationStatus.HIDDEN_BY_ADMIN;
    }
}
