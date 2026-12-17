package com.ats.recruitment.repository;

import com.ats.recruitment.entity.EmailChangeRequest;
import com.ats.recruitment.entity.EmailChangeStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmailChangeRequestRepository extends JpaRepository<EmailChangeRequest, Long> {

    Optional<EmailChangeRequest> findFirstByUserIdAndStatusOrderByCreatedAtDesc(Long userId, EmailChangeStatus status);

    void deleteAllByUserId(Long userId);
}
