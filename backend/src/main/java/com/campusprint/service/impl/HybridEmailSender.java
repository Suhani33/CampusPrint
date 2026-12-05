package com.campusprint.service.impl;

import com.campusprint.config.AppProperties;
import com.campusprint.service.EmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Sends SMTP emails when enabled; always records recent messages in an in-memory dev outbox
 * when mail.enabled=false so local testers can inspect OTPs without external SMTP credentials.
 */
@Service
public class HybridEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(HybridEmailSender.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final AppProperties appProperties;
    private final Deque<DevEmailRecord> devOutbox = new LinkedList<>();

    public HybridEmailSender(ObjectProvider<JavaMailSender> mailSenderProvider, AppProperties appProperties) {
        this.mailSenderProvider = mailSenderProvider;
        this.appProperties = appProperties;
    }

    @Override
    public void sendEmail(String to, String subject, String body) {
        recordDevOutbox(to, subject, body);

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (appProperties.getMail().isEnabled() && mailSender != null) {
            CompletableFuture.runAsync(() -> {
                try {
                    SimpleMailMessage msg = new SimpleMailMessage();
                    msg.setFrom(appProperties.getMail().getFrom());
                    msg.setTo(to);
                    msg.setSubject(subject);
                    msg.setText(body);
                    mailSender.send(msg);
                    log.info("SMTP email sent to {} | Subject: {}", to, subject);
                } catch (Exception ex) {
                    log.error("Failed to send SMTP email to {}: {}", to, ex.getMessage());
                }
            });
        } else {
            log.info("[DEV EMAIL] To: {} | Subject: {}\n{}", to, subject, body);
        }
    }

    private synchronized void recordDevOutbox(String to, String subject, String body) {
        devOutbox.addFirst(new DevEmailRecord(to, subject, body, LocalDateTime.now()));
        while (devOutbox.size() > 30) {
            devOutbox.removeLast();
        }
    }

    @Override
    public synchronized List<DevEmailRecord> getRecentDevEmails() {
        return Collections.unmodifiableList(new LinkedList<>(devOutbox));
    }

    @Override
    public synchronized String findLatestOtpForEmail(String email) {
        return devOutbox.stream()
                .filter(e -> e.to().equalsIgnoreCase(email))
                .map(DevEmailRecord::body)
                .findFirst()
                .orElse(null);
    }
}
