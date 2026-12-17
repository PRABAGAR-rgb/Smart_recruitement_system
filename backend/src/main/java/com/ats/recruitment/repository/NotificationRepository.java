package com.ats.recruitment.repository;

import com.ats.recruitment.entity.Notification;
import com.ats.recruitment.entity.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    List<Notification> findAllByUserIdAndReadFalseOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndReadFalse(Long userId);

    boolean existsByUserIdAndTypeAndRelatedEntityTypeAndRelatedEntityIdAndTitleAndMessageAndReadFalse(
            Long userId,
            NotificationType type,
            String relatedEntityType,
            Long relatedEntityId,
            String title,
            String message
    );

    void deleteAllByUserId(Long userId);
}
