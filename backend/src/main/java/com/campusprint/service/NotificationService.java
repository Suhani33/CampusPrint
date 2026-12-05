package com.campusprint.service;

import com.campusprint.model.entity.Admin;
import com.campusprint.model.entity.Notification;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.entity.Student;
import com.campusprint.model.enums.UserRole;
import com.campusprint.repository.AdminRepository;
import com.campusprint.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Notification service demonstrating method Overloading for single-user vs order-event notifications.
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AdminRepository adminRepository;
    private final EmailSender emailSender;

    public NotificationService(NotificationRepository notificationRepository,
                               AdminRepository adminRepository,
                               EmailSender emailSender) {
        this.notificationRepository = notificationRepository;
        this.adminRepository = adminRepository;
        this.emailSender = emailSender;
    }

    @Transactional
    public void notify(Student student, PrintOrder order, String title, String message) {
        notificationRepository.save(new Notification(
                UserRole.ROLE_STUDENT, student.getId(), order, title, message));
        emailSender.sendEmail(student.getEmail(), "[CampusPrint] " + title, message);
    }

    @Transactional
    public void notify(Student student, String title, String message) {
        notify(student, null, title, message);
    }

    @Transactional
    public void notifyShopAdmins(PrintOrder order, String title, String message) {
        List<Admin> admins = adminRepository.findByPrintShopIdAndActiveTrue(order.getPrintShop().getId());
        for (Admin admin : admins) {
            notificationRepository.save(new Notification(
                    UserRole.ROLE_ADMIN, admin.getId(), order, title, message));
        }
    }

    public List<Notification> getNotifications(UserRole role, Long userId) {
        return notificationRepository.findByRecipientRoleAndRecipientIdOrderByCreatedAtDesc(role, userId);
    }

    public long countUnread(UserRole role, Long userId) {
        return notificationRepository.countByRecipientRoleAndRecipientIdAndReadFalse(role, userId);
    }

    @Transactional
    public void markAllRead(UserRole role, Long userId) {
        List<Notification> list = getNotifications(role, userId);
        list.forEach(Notification::markRead);
        notificationRepository.saveAll(list);
    }
}
