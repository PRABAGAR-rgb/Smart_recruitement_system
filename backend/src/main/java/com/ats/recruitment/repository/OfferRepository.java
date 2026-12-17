package com.ats.recruitment.repository;

import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.OfferStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OfferRepository extends JpaRepository<Offer, Long> {

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.job.recruiter", "application.job.recruiter.user",
            "application.candidate", "application.candidate.user",
            "createdByUser", "updatedByUser"
    })
    Optional<Offer> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.candidate", "application.candidate.user",
            "createdByUser", "updatedByUser"
    })
    List<Offer> findAllByApplicationIdOrderByCreatedAtDesc(Long applicationId);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.job.recruiter", "application.job.recruiter.user",
            "application.candidate", "application.candidate.user",
            "createdByUser", "updatedByUser"
    })
    List<Offer> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.job.recruiter", "application.job.recruiter.user",
            "application.candidate", "application.candidate.user",
            "createdByUser", "updatedByUser"
    })
    List<Offer> findAllByApplicationJobRecruiterUserIdOrderByCreatedAtDesc(Long recruiterUserId);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.job.recruiter", "application.job.recruiter.user",
            "application.candidate", "application.candidate.user",
            "createdByUser", "updatedByUser"
    })
    List<Offer> findAllByApplicationJobCompanyIdOrderByCreatedAtDesc(Long companyId);

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.company",
            "application.candidate", "application.candidate.user"
    })
    List<Offer> findAllByApplicationCandidateUserIdAndStatusInOrderByCreatedAtDesc(
            Long candidateUserId,
            Collection<OfferStatus> statuses
    );

    @EntityGraph(attributePaths = {
            "application", "application.job", "application.job.recruiter", "application.job.recruiter.user",
            "application.candidate", "application.candidate.user"
    })
    List<Offer> findAllByStatusAndExpirationDateBefore(OfferStatus status, LocalDate date);

    boolean existsByApplicationIdAndStatusIn(Long applicationId, Collection<OfferStatus> statuses);

    @EntityGraph(attributePaths = {"application", "application.job"})
    List<Offer> findAllByApplicationJobIdIn(List<Long> jobIds);
}
