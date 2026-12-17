package com.ats.recruitment.repository;

import com.ats.recruitment.entity.ApplicationStatusHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationStatusHistoryRepository extends JpaRepository<ApplicationStatusHistory, Long> {

    @EntityGraph(attributePaths = {"changedByUser"})
    List<ApplicationStatusHistory> findAllByApplicationIdOrderByChangedAtAsc(Long applicationId);
}
