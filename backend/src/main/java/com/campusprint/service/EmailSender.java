package com.campusprint.service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Abstraction for outbound email delivery (SMTP in production vs. Dev preview mailbox locally).
 */
public interface EmailSender {
    void sendEmail(String to, String subject, String body);

    List<DevEmailRecord> getRecentDevEmails();

    String findLatestOtpForEmail(String email);

    record DevEmailRecord(String to, String subject, String body, LocalDateTime sentAt) {
    }
}
