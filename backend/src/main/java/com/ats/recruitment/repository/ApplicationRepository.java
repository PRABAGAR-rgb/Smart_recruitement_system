package com.ats.recruitment.repository;

import com.ats.recruitment.entity.Application;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    boolean existsByJobIdAndCandidateId(Long jobId, Long candidateId);

    long countByJobId(Long jobId);

    @EntityGraph(attributePaths = {"job", "job.company", "job.recruiter", "job.recruiter.user", "candidate", "candidate.user", "resume"})
    List<Application> findAllByCandidateIdOrderByAppliedAtDesc(Long candidateId);

    @EntityGraph(attributePaths = {"job", "job.company", "job.recruiter", "job.recruiter.user", "candidate", "candidate.user", "resume"})
    List<Application> findAllByJobIdOrderByAppliedAtDesc(Long jobId);

    @EntityGraph(attributePaths = {"job", "job.company", "job.recruiter", "job.recruiter.user", "candidate", "candidate.user", "resume"})
    Optional<Application> findWithDetailsById(Long id);

    boolean existsByResumeIdAndJobRecruiterUserId(Long resumeId, Long recruiterUserId);

    boolean existsByResumeIdAndJobCompanyId(Long resumeId, Long companyId);

    List<Application> findAllByResumeId(Long resumeId);

    @EntityGraph(attributePaths = {"job", "job.company", "job.recruiter", "job.recruiter.user", "candidate", "candidate.user", "resume"})
    List<Application> findAllByJobIdInOrderByAppliedAtDesc(List<Long> jobIds);

    boolean existsByStatusIgnoreCase(String status);

    @Query("SELECT DISTINCT UPPER(a.status) FROM Application a WHERE a.status IS NOT NULL")
    List<String> findDistinctStatuses();
}
