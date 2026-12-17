package com.ats.recruitment.repository;

import com.ats.recruitment.entity.EmailDeliveryEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmailDeliveryEventRepository extends JpaRepository<EmailDeliveryEvent, Long> {

    Optional<EmailDeliveryEvent> findFirstByApplicationIdOrderByCreatedAtDesc(Long applicationId);

    Optional<EmailDeliveryEvent> findFirstByProviderMessageIdOrderByCreatedAtDesc(String providerMessageId);

    Optional<EmailDeliveryEvent> findFirstByDedupeKeyAndRecipientEmailIgnoreCaseOrderByCreatedAtDesc(
            String dedupeKey,
            String recipientEmail
    );

    Optional<EmailDeliveryEvent> findFirstByRecipientEmailIgnoreCaseAndSubjectOrderByCreatedAtDesc(
            String recipientEmail,
            String subject
    );
}
