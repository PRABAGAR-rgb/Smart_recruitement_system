package com.ats.recruitment.repository;

import com.ats.recruitment.entity.InterviewFeedback;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewFeedbackRepository extends JpaRepository<InterviewFeedback, Long> {

    @EntityGraph(attributePaths = {"interviewerUser"})
    List<InterviewFeedback> findAllByInterviewIdOrderBySubmittedAtDesc(Long interviewId);

    Optional<InterviewFeedback> findByInterviewIdAndInterviewerUserId(Long interviewId, Long interviewerUserId);
}
