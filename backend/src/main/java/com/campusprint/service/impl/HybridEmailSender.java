package com.campusprint.service.impl;

import com.campusprint.config.AppProperties;
import com.campusprint.service.EmailSender;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Sends outbound emails via Brevo HTTPS API (port 443, cloud-friendly) when configured,
 * otherwise via JavaMailSender SMTP, and always records recent messages in the local dev outbox.
 */
@Service
public class HybridEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(HybridEmailSender.class);
    private static final URI BREVO_ENDPOINT = URI.create("https://api.brevo.com/v3/smtp/email");

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final Deque<DevEmailRecord> devOutbox = new LinkedList<>();

    public HybridEmailSender(ObjectProvider<JavaMailSender> mailSenderProvider,
                             AppProperties appProperties,
                             ObjectMapper objectMapper) {
        this.mailSenderProvider = mailSenderProvider;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    public void sendEmail(String to, String subject, String body) {
        recordDevOutbox(to, subject, body);

        if (!appProperties.getMail().isEnabled()) {
            log.info("[DEV EMAIL] To: {} | Subject: {}\n{}", to, subject, body);
            return;
        }

        String brevoKey = appProperties.getMail().getBrevoApiKey();
        if (brevoKey != null && !brevoKey.isBlank()) {
            CompletableFuture.runAsync(() -> sendViaBrevoHttps(brevoKey.trim(), to, subject, body));
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender != null) {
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
            log.warn("Mail enabled but neither Brevo API key nor JavaMailSender is configured.");
        }
    }

    private void sendViaBrevoHttps(String apiKey, String to, String subject, String body) {
        try {
            Map<String, Object> payload = Map.of(
                    "sender", Map.of("name", "CampusPrint", "email", appProperties.getMail().getFrom()),
                    "to", List.of(Map.of("email", to)),
                    "subject", subject,
                    "textContent", body
            );
            byte[] jsonBytes = objectMapper.writeValueAsBytes(payload);
            HttpURLConnection conn = (HttpURLConnection) BREVO_ENDPOINT.toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(15_000);
            conn.setDoOutput(true);
            conn.setRequestProperty("accept", "application/json");
            conn.setRequestProperty("content-type", "application/json");
            conn.setRequestProperty("api-key", apiKey);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBytes);
            }

            int status = conn.getResponseCode();
            if (status >= 200 && status < 300) {
                log.info("Brevo HTTPS email sent to {} | Subject: {}", to, subject);
            } else {
                String err = new String(conn.getErrorStream() != null ? conn.getErrorStream().readAllBytes() : new byte[0], StandardCharsets.UTF_8);
                log.error("Brevo HTTPS email failed ({}) to {}: {}", status, to, err);
            }
            conn.disconnect();
        } catch (Exception ex) {
            log.error("Failed to send Brevo HTTPS email to {}: {}", to, ex.getMessage());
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
