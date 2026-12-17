package com.ats.recruitment.repository;

import com.ats.recruitment.entity.HiringDecision;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HiringDecisionRepository extends JpaRepository<HiringDecision, Long> {

    @EntityGraph(attributePaths = {"decidedByUser"})
    List<HiringDecision> findAllByApplicationIdOrderByDecidedAtDesc(Long applicationId);
}
