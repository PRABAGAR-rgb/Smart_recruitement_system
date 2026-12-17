package com.ats.recruitment.repository;

import com.ats.recruitment.entity.JobApprovalHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobApprovalHistoryRepository extends JpaRepository<JobApprovalHistory, Long> {

    @EntityGraph(attributePaths = {"actorUser"})
    List<JobApprovalHistory> findAllByJobIdOrderByCreatedAtDescIdDesc(Long jobId);
}
