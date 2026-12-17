package com.ats.recruitment.repository;

import com.ats.recruitment.entity.AuditLog;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @EntityGraph(attributePaths = {"actorUser"})
    List<AuditLog> findAllByOrderByCreatedAtDescIdDesc();

    @EntityGraph(attributePaths = {"actorUser"})
    List<AuditLog> findTop100ByActionInOrderByCreatedAtDescIdDesc(List<String> actions);
}
