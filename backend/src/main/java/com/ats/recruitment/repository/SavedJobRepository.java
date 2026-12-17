package com.ats.recruitment.repository;

import com.ats.recruitment.entity.SavedJob;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SavedJobRepository extends JpaRepository<SavedJob, Long> {

    @EntityGraph(attributePaths = {"job", "job.company", "job.jobSkills", "job.jobSkills.skill"})
    List<SavedJob> findAllByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    Optional<SavedJob> findByCandidateIdAndJobId(Long candidateId, Long jobId);

    boolean existsByCandidateIdAndJobId(Long candidateId, Long jobId);

    long countByCandidateId(Long candidateId);

    void deleteByCandidateIdAndJobId(Long candidateId, Long jobId);

    void deleteAllByCandidateId(Long candidateId);
}
