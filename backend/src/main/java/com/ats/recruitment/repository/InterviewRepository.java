package com.ats.recruitment.repository;

import com.ats.recruitment.entity.Interview;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.InterviewType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InterviewRepository extends JpaRepository<Interview, Long> {

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.job.recruiter", "application.job.recruiter.user",
            "application.candidate", "application.candidate.user",
            "application.resume", "scheduledByUser", "interviewers", "interviewers.user"
    })
    Optional<Interview> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.candidate", "application.candidate.user",
            "application.resume", "scheduledByUser", "interviewers", "interviewers.user"
    })
    List<Interview> findAllByApplicationIdOrderByScheduledAtAsc(Long applicationId);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.candidate", "application.candidate.user",
            "interviewers", "interviewers.user"
    })
    List<Interview> findAllByApplicationCandidateUserIdOrderByScheduledAtAsc(Long candidateUserId);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.candidate", "application.candidate.user",
            "application.resume", "scheduledByUser", "interviewers", "interviewers.user"
    })
    List<Interview> findDistinctByInterviewersUserIdOrderByScheduledAtAsc(Long interviewerUserId);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.candidate", "application.candidate.user",
            "application.resume", "scheduledByUser", "interviewers", "interviewers.user"
    })
    List<Interview> findAllByApplicationJobRecruiterUserIdOrderByScheduledAtAsc(Long recruiterUserId);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.candidate", "application.candidate.user",
            "application.resume", "scheduledByUser", "interviewers", "interviewers.user"
    })
    List<Interview> findAllByApplicationJobCompanyIdOrderByScheduledAtAsc(Long companyId);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.candidate", "application.candidate.user",
            "application.resume", "scheduledByUser", "interviewers", "interviewers.user"
    })
    List<Interview> findAllByOrderByScheduledAtAsc();

    boolean existsByInterviewersUserIdAndApplicationResumeId(Long interviewerUserId, Long resumeId);

    boolean existsByInterviewTypeAndStatusIn(InterviewType interviewType, List<InterviewStatus> statuses);

    boolean existsByApplicationIdAndScheduledAtAndTitleIgnoreCaseAndStatusIn(
            Long applicationId,
            LocalDateTime scheduledAt,
            String title,
            Collection<InterviewStatus> statuses
    );

    @EntityGraph(attributePaths = {"application", "application.job"})
    List<Interview> findAllByApplicationJobIdIn(List<Long> jobIds);
}
