package com.bank.mobileapp.repository;

import com.bank.mobileapp.model.OtpVerification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OtpVerificationRepo extends JpaRepository<OtpVerification, Long> {

    Optional<OtpVerification> findTopByUsernameAndUsedFalseOrderByCreatedAtDesc(String username);

    Optional<OtpVerification> findTopByUsernameOrderByCreatedAtDesc(String username);

    List<OtpVerification> findByUsernameAndUsedFalse(String username);

    long countByUsernameAndCreatedAtAfter(String username, Instant since);
}