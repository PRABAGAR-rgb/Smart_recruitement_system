package com.ats.recruitment.repository;

import com.ats.recruitment.entity.AccountDeletionRequest;
import com.ats.recruitment.entity.AccountDeletionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountDeletionRequestRepository extends JpaRepository<AccountDeletionRequest, Long> {

    Optional<AccountDeletionRequest> findFirstByUserIdAndStatusOrderByCreatedAtDesc(
            Long userId,
            AccountDeletionStatus status
    );
}
