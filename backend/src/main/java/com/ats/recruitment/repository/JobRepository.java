package com.ats.recruitment.repository;

import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobRepository extends JpaRepository<Job, Long> {

    @EntityGraph(attributePaths = {"company", "recruiter", "recruiter.user", "jobSkills", "jobSkills.skill"})
    Optional<Job> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"company", "recruiter", "recruiter.user", "jobSkills", "jobSkills.skill"})
    List<Job> findAllByStatusOrderByCreatedAtDesc(JobStatus status);

    @EntityGraph(attributePaths = {"company", "recruiter", "recruiter.user", "jobSkills", "jobSkills.skill"})
    List<Job> findAllByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);

    @EntityGraph(attributePaths = {"company", "recruiter", "recruiter.user", "jobSkills", "jobSkills.skill"})
    List<Job> findAllByCompanyIdOrderByCreatedAtDesc(Long companyId);

    @EntityGraph(attributePaths = {"company", "recruiter", "recruiter.user", "jobSkills", "jobSkills.skill"})
    List<Job> findAllByOrderByCreatedAtDesc();

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, JobStatus status);
}
