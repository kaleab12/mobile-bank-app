package com.bank.mobileapp.otp;

import com.bank.mobileapp.exception.InvalidCodeException;
import com.bank.mobileapp.exception.TooManyRequestsException;
import com.bank.mobileapp.model.OtpVerification;
import com.bank.mobileapp.repository.OtpVerificationRepo;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class OtpService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int VALID_MINUTES = 5;
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_PER_HOUR = 5;
    private static final int MIN_SECONDS_BETWEEN_CODES = 60;
    private static final String INVALID_CODE = "invalid or expired code";
    private static final String TOO_MANY = "too many requests, try again later";

    private final OtpVerificationRepo repo;
    private final ApplicationEventPublisher events;
    private final PasswordEncoder encoder;

    public OtpService(OtpVerificationRepo repo, ApplicationEventPublisher events, PasswordEncoder encoder) {
        this.repo = repo;
        this.events = events;
        this.encoder = encoder;
    }

    @Transactional
    public void issueCode(String username, String destination, String pendingPasswordHash) {
        Instant now = Instant.now();

        repo.findTopByUsernameOrderByCreatedAtDesc(username).ifPresent(last -> {
            if (last.getCreatedAt().isAfter(now.minusSeconds(MIN_SECONDS_BETWEEN_CODES))) {
                throw new TooManyRequestsException(TOO_MANY);
            }
        });
        if (repo.countByUsernameAndCreatedAtAfter(username, now.minus(1, ChronoUnit.HOURS)) >= MAX_PER_HOUR) {
            throw new TooManyRequestsException(TOO_MANY);
        }

        // older unused codes stop working as soon as a new one is issued
        repo.findByUsernameAndUsedFalse(username).forEach(old -> old.setUsed(true));

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));

        OtpVerification otp = new OtpVerification();
        otp.setUsername(username);
        otp.setDestination(destination);
        otp.setCodeHash(encoder.encode(code));
        otp.setPendingPasswordHash(pendingPasswordHash);
        otp.setCreatedAt(now);
        otp.setExpiresAt(now.plus(VALID_MINUTES, ChronoUnit.MINUTES));
        otp.setAttempts(0);
        otp.setUsed(false);
        repo.save(otp);

        // delivered by OtpDeliveryListener, after this transaction commits
        events.publishEvent(new OtpIssuedEvent(destination, code));
    }

    // noRollbackFor: the attempts counter must be saved even though we throw
    @Transactional(noRollbackFor = InvalidCodeException.class)
    public OtpVerification verify(String username, String code) {
        OtpVerification otp = repo.findTopByUsernameAndUsedFalseOrderByCreatedAtDesc(username)
                .orElseThrow(() -> new InvalidCodeException(INVALID_CODE));

        if (otp.getExpiresAt().isBefore(Instant.now()) || otp.getAttempts() >= MAX_ATTEMPTS) {
            otp.setUsed(true);
            throw new InvalidCodeException(INVALID_CODE);
        }

        if (code == null || !encoder.matches(code.trim(), otp.getCodeHash())) {
            otp.setAttempts(otp.getAttempts() + 1);
            if (otp.getAttempts() >= MAX_ATTEMPTS) {
                otp.setUsed(true);
            }
            throw new InvalidCodeException(INVALID_CODE);
        }

        otp.setUsed(true);   // one use only
        return otp;
    }

    @Transactional
    public void resend(String username) {
        repo.findTopByUsernameOrderByCreatedAtDesc(username)
                .ifPresent(last -> issueCode(username, last.getDestination(), last.getPendingPasswordHash()));
    }
}