package com.ats.recruitment.repository;

import com.ats.recruitment.entity.Recruiter;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecruiterRepository extends JpaRepository<Recruiter, Long> {

    @EntityGraph(attributePaths = {"company", "user"})
    Optional<Recruiter> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"company", "user"})
    List<Recruiter> findAllByCompanyIdOrderByUserFullNameAsc(Long companyId);

    long countByCompanyId(Long companyId);
}
