package com.campusprint.service;

import com.campusprint.dto.ResetPasswordDto;
import com.campusprint.dto.StudentRegistrationDto;
import com.campusprint.model.entity.Student;

/**
 * Abstraction for OTP-backed student registration and password recovery.
 */
public interface OtpService {

    void initiateRegistration(StudentRegistrationDto registrationDto);

    Student verifyRegistrationOtp(String email, String otp);

    void resendRegistrationOtp(String email);

    void initiatePasswordReset(String email);

    void resetPasswordWithOtp(ResetPasswordDto resetDto);
}
