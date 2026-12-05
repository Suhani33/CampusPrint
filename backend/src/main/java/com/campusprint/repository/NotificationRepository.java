package com.campusprint.repository;

import com.campusprint.model.entity.Notification;
import com.campusprint.model.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientRoleAndRecipientIdOrderByCreatedAtDesc(UserRole role, Long recipientId);
    long countByRecipientRoleAndRecipientIdAndReadFalse(UserRole role, Long recipientId);
}
