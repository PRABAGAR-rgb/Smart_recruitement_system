package com.ats.recruitment.repository;

import com.ats.recruitment.entity.InterviewHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterviewHistoryRepository extends JpaRepository<InterviewHistory, Long> {

    @EntityGraph(attributePaths = {"changedByUser"})
    List<InterviewHistory> findAllByInterviewIdOrderByChangedAtDesc(Long interviewId);
}
