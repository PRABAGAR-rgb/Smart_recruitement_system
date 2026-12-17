package com.ats.recruitment.repository;

import com.ats.recruitment.entity.OnboardingTask;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OnboardingTaskRepository extends JpaRepository<OnboardingTask, Long> {

    @EntityGraph(attributePaths = {"ownerUser", "completedByUser"})
    List<OnboardingTask> findAllByHandoffIdOrderByDueDateAscIdAsc(Long handoffId);

    @EntityGraph(attributePaths = {
            "handoff", "handoff.job", "handoff.job.recruiter", "handoff.job.recruiter.user",
            "handoff.candidate", "handoff.candidate.user",
            "ownerUser", "completedByUser"
    })
    Optional<OnboardingTask> findWithHandoffById(Long id);
}
