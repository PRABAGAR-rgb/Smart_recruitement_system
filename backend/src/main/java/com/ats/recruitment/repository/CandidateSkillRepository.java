package com.ats.recruitment.repository;

import com.ats.recruitment.entity.CandidateSkill;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CandidateSkillRepository extends JpaRepository<CandidateSkill, Long> {

    @EntityGraph(attributePaths = {"skill"})
    List<CandidateSkill> findAllByCandidateIdOrderBySkillNameAsc(Long candidateId);

    void deleteAllByCandidateId(Long candidateId);
}
