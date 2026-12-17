package com.ats.recruitment.repository;

import com.ats.recruitment.entity.Resume;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ResumeRepository extends JpaRepository<Resume, Long> {

    List<Resume> findAllByCandidateIdOrderByUploadedAtDesc(Long candidateId);

    Optional<Resume> findByIdAndCandidateId(Long id, Long candidateId);

    Optional<Resume> findFirstByCandidateIdAndPrimaryTrue(Long candidateId);
}
