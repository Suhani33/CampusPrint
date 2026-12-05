package com.campusprint.service.impl;

import com.campusprint.config.AppProperties;
import com.campusprint.dto.ResetPasswordDto;
import com.campusprint.dto.StudentRegistrationDto;
import com.campusprint.exception.CampusPrintException;
import com.campusprint.exception.OtpVerificationException;
import com.campusprint.exception.ResourceNotFoundException;
import com.campusprint.model.entity.EmailOtpVerification;
import com.campusprint.model.entity.Student;
import com.campusprint.model.enums.OtpPurpose;
import com.campusprint.repository.EmailOtpRepository;
import com.campusprint.repository.StudentRepository;
import com.campusprint.service.EmailSender;
import com.campusprint.service.NotificationService;
import com.campusprint.service.OtpService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class EmailOtpService implements OtpService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailOtpRepository otpRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailSender emailSender;
    private final NotificationService notificationService;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;

    public EmailOtpService(EmailOtpRepository otpRepository,
                           StudentRepository studentRepository,
                           PasswordEncoder passwordEncoder,
                           EmailSender emailSender,
                           NotificationService notificationService,
                           AppProperties appProperties,
                           ObjectMapper objectMapper) {
        this.otpRepository = otpRepository;
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailSender = emailSender;
        this.notificationService = notificationService;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void initiateRegistration(StudentRegistrationDto dto) {
        String email = dto.getEmail().trim().toLowerCase();
        String usn = dto.getUsn().trim().toUpperCase();

        validateCollegeDomain(email);

        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new CampusPrintException("Password and Confirm Password do not match.");
        }
        if (studentRepository.existsByEmailIgnoreCase(email)) {
            throw new CampusPrintException("An account with this college email already exists.");
        }
        if (studentRepository.existsByUsnIgnoreCase(usn)) {
            throw new CampusPrintException("An account with this USN / Student ID is already registered.");
        }

        PendingRegistrationPayload payload = new PendingRegistrationPayload(
                dto.getFullName().trim(),
                email,
                usn,
                dto.getDepartment().trim(),
                dto.getSemester(),
                passwordEncoder.encode(dto.getPassword())
        );

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new CampusPrintException("Failed to prepare registration request.", e);
        }

        otpRepository.deleteByEmailIgnoreCaseAndPurpose(email, OtpPurpose.REGISTRATION);

        String rawOtp = generateSixDigitOtp();
        LocalDateTime now = LocalDateTime.now();

        EmailOtpVerification otpRecord = new EmailOtpVerification();
        otpRecord.setEmail(email);
        otpRecord.setOtpHash(passwordEncoder.encode(rawOtp));
        otpRecord.setPurpose(OtpPurpose.REGISTRATION);
        otpRecord.setPendingPayloadJson(payloadJson);
        otpRecord.setLastSentAt(now);
        otpRecord.setExpiresAt(now.plusMinutes(appProperties.getAuth().getOtpExpiryMinutes()));
        otpRepository.save(otpRecord);

        emailSender.sendEmail(
                email,
                "CampusPrint - Email Verification OTP",
                "Hello " + dto.getFullName() + ",\n\n"
                        + "Your CampusPrint registration OTP is: " + rawOtp + "\n"
                        + "This code expires in " + appProperties.getAuth().getOtpExpiryMinutes() + " minutes.\n\n"
                        + "If you did not request this, please ignore this email."
        );
    }

    @Override
    @Transactional
    public Student verifyRegistrationOtp(String email, String rawOtp) {
        String normalizedEmail = email.trim().toLowerCase();
        EmailOtpVerification record = otpRepository
                .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(normalizedEmail, OtpPurpose.REGISTRATION)
                .orElseThrow(() -> new OtpVerificationException("No pending registration found for this email."));

        validateOtpAttempt(record, rawOtp);

        PendingRegistrationPayload payload;
        try {
            payload = objectMapper.readValue(record.getPendingPayloadJson(), PendingRegistrationPayload.class);
        } catch (JsonProcessingException e) {
            throw new OtpVerificationException("Corrupted registration payload. Please register again.");
        }

        if (studentRepository.existsByEmailIgnoreCase(payload.email()) || studentRepository.existsByUsnIgnoreCase(payload.usn())) {
            throw new CampusPrintException("Account already exists.");
        }

        Student student = new Student(
                payload.fullName(),
                payload.email(),
                payload.passwordHash(),
                payload.usn(),
                payload.department(),
                payload.semester()
        );
        student.setEmailVerified(true);
        Student saved = studentRepository.save(student);

        record.setVerified(true);
        otpRepository.save(record);

        notificationService.notify(
                saved,
                "Welcome to CampusPrint!",
                "Your college email has been verified and your CampusPrint student account is active."
        );
        return saved;
    }

    @Override
    @Transactional
    public void resendRegistrationOtp(String email) {
        String normalizedEmail = email.trim().toLowerCase();
        EmailOtpVerification record = otpRepository
                .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(normalizedEmail, OtpPurpose.REGISTRATION)
                .orElseThrow(() -> new OtpVerificationException("No pending registration found for " + normalizedEmail));

        if (record.isVerified()) {
            throw new OtpVerificationException("This email is already verified. Please log in.");
        }

        int cooldown = appProperties.getAuth().getOtpResendCooldownSeconds();
        long remaining = record.secondsUntilResendAllowed(cooldown);
        if (remaining > 0) {
            throw new OtpVerificationException("Please wait " + remaining + " seconds before requesting a new OTP.");
        }

        String rawOtp = generateSixDigitOtp();
        LocalDateTime now = LocalDateTime.now();
        record.setOtpHash(passwordEncoder.encode(rawOtp));
        record.setLastSentAt(now);
        record.setExpiresAt(now.plusMinutes(appProperties.getAuth().getOtpExpiryMinutes()));
        record.setAttemptCount(0);
        otpRepository.save(record);

        emailSender.sendEmail(
                normalizedEmail,
                "CampusPrint - Resent Verification OTP",
                "Your new CampusPrint verification OTP is: " + rawOtp + "\n"
                        + "This code expires in " + appProperties.getAuth().getOtpExpiryMinutes() + " minutes."
        );
    }

    @Override
    @Transactional
    public void initiatePasswordReset(String email) {
        String normalizedEmail = email.trim().toLowerCase();
        Student student = studentRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("No student account found with email " + normalizedEmail));

        otpRepository.deleteByEmailIgnoreCaseAndPurpose(normalizedEmail, OtpPurpose.PASSWORD_RESET);

        String rawOtp = generateSixDigitOtp();
        LocalDateTime now = LocalDateTime.now();

        EmailOtpVerification record = new EmailOtpVerification();
        record.setEmail(normalizedEmail);
        record.setOtpHash(passwordEncoder.encode(rawOtp));
        record.setPurpose(OtpPurpose.PASSWORD_RESET);
        record.setLastSentAt(now);
        record.setExpiresAt(now.plusMinutes(appProperties.getAuth().getOtpExpiryMinutes()));
        otpRepository.save(record);

        emailSender.sendEmail(
                normalizedEmail,
                "CampusPrint - Password Reset OTP",
                "Hello " + student.getFullName() + ",\n\n"
                        + "Your password reset OTP is: " + rawOtp + "\n"
                        + "It expires in " + appProperties.getAuth().getOtpExpiryMinutes() + " minutes."
        );
    }

    @Override
    @Transactional
    public void resetPasswordWithOtp(ResetPasswordDto dto) {
        if (!dto.getNewPassword().equals(dto.getConfirmPassword())) {
            throw new CampusPrintException("New password and confirmation do not match.");
        }
        String normalizedEmail = dto.getEmail().trim().toLowerCase();
        EmailOtpVerification record = otpRepository
                .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(normalizedEmail, OtpPurpose.PASSWORD_RESET)
                .orElseThrow(() -> new OtpVerificationException("No password reset OTP found for this email."));

        validateOtpAttempt(record, dto.getOtp());

        Student student = studentRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found."));
        student.setPasswordHash(passwordEncoder.encode(dto.getNewPassword()));
        studentRepository.save(student);

        record.setVerified(true);
        otpRepository.save(record);

        notificationService.notify(
                student,
                "Password Updated",
                "Your CampusPrint account password has been successfully reset."
        );
    }

    public void validateCollegeDomain(String email) {
        int atIdx = email.lastIndexOf('@');
        if (atIdx < 1 || atIdx == email.length() - 1) {
            throw new CampusPrintException("Invalid email address format.");
        }
        String domain = email.substring(atIdx + 1).toLowerCase();
        List<String> allowed = appProperties.getAuth().getAllowedDomains();
        boolean matches = allowed.stream().anyMatch(d -> domain.equalsIgnoreCase(d.trim()) || domain.endsWith("." + d.trim()));
        if (!matches) {
            throw new CampusPrintException("Only official college email domains are allowed (" + String.join(", ", allowed) + ").");
        }
    }

    private void validateOtpAttempt(EmailOtpVerification record, String rawOtp) {
        if (record.isVerified()) {
            throw new OtpVerificationException("This OTP has already been used.");
        }
        if (record.isExpired()) {
            throw new OtpVerificationException("OTP has expired. Please request a new OTP.");
        }
        if (record.getAttemptCount() >= appProperties.getAuth().getOtpMaxAttempts()) {
            throw new OtpVerificationException("Maximum OTP attempts exceeded. Please request a new OTP.");
        }
        if (!passwordEncoder.matches(rawOtp.trim(), record.getOtpHash())) {
            record.incrementAttempts();
            otpRepository.save(record);
            throw new OtpVerificationException("Invalid OTP. Please check and try again.");
        }
    }

    private String generateSixDigitOtp() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    public record PendingRegistrationPayload(
            String fullName,
            String email,
            String usn,
            String department,
            Integer semester,
            String passwordHash
    ) {
    }
}
