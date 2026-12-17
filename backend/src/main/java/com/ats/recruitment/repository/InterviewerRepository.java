package com.ats.recruitment.repository;

import com.ats.recruitment.entity.Interviewer;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewerRepository extends JpaRepository<Interviewer, Long> {

    @EntityGraph(attributePaths = {"user"})
    Optional<Interviewer> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user"})
    List<Interviewer> findAllByCompanyId(Long companyId);
}
