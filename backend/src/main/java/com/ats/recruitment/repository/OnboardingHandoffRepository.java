package com.ats.recruitment.repository;

import com.ats.recruitment.entity.OnboardingHandoff;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OnboardingHandoffRepository extends JpaRepository<OnboardingHandoff, Long> {

    @EntityGraph(attributePaths = {
            "offer", "application", "job", "job.company", "job.recruiter", "job.recruiter.user",
            "candidate", "candidate.user", "handoffOwnerUser"
    })
    Optional<OnboardingHandoff> findWithDetailsById(Long id);

    Optional<OnboardingHandoff> findByOfferId(Long offerId);

    @EntityGraph(attributePaths = {
            "offer", "application", "job", "job.company", "job.recruiter", "job.recruiter.user",
            "candidate", "candidate.user", "handoffOwnerUser"
    })
    List<OnboardingHandoff> findAllByOrderByTargetStartDateAscCreatedAtDesc();

    @EntityGraph(attributePaths = {
            "offer", "application", "job", "job.company", "job.recruiter", "job.recruiter.user",
            "candidate", "candidate.user", "handoffOwnerUser"
    })
    List<OnboardingHandoff> findAllByJobRecruiterUserIdOrderByTargetStartDateAscCreatedAtDesc(Long recruiterUserId);

    @EntityGraph(attributePaths = {
            "offer", "application", "job", "job.company", "job.recruiter", "job.recruiter.user",
            "candidate", "candidate.user", "handoffOwnerUser"
    })
    List<OnboardingHandoff> findAllByJobCompanyIdOrderByTargetStartDateAscCreatedAtDesc(Long companyId);

    @EntityGraph(attributePaths = {
            "offer", "application", "job", "job.company",
            "candidate", "candidate.user", "handoffOwnerUser"
    })
    List<OnboardingHandoff> findAllByCandidateUserIdOrderByTargetStartDateAscCreatedAtDesc(Long candidateUserId);
}
