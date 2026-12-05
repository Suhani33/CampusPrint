package com.campusprint.repository;

import com.campusprint.model.entity.EmailOtpVerification;
import com.campusprint.model.enums.OtpPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmailOtpRepository extends JpaRepository<EmailOtpVerification, Long> {
    Optional<EmailOtpVerification> findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(
            String email, OtpPurpose purpose);
    void deleteByEmailIgnoreCaseAndPurpose(String email, OtpPurpose purpose);
}
