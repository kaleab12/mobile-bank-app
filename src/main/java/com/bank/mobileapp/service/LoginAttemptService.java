package com.bank.mobileapp.service;

import com.bank.mobileapp.repository.MobileBankRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    private final MobileBankRepo repo;
    private final int maxAttempts;
    private final long lockMinutes;

    public LoginAttemptService(MobileBankRepo repo,
                               @Value("${app.lockout.max-attempts}") int maxAttempts,
                               @Value("${app.lockout.minutes}") long lockMinutes) {
        this.repo = repo;
        this.maxAttempts = maxAttempts;
        this.lockMinutes = lockMinutes;
    }

    @Transactional(readOnly = true)
    public boolean isLocked(String username) {
        return repo.findByUsername(username)
                .map(u -> u.getLockedUntil() != null && u.getLockedUntil().isAfter(Instant.now()))
                .orElse(false);
    }

    // REQUIRES_NEW: saved in its own transaction, so the count survives the exception
    // that the failed login throws right afterwards
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String username) {
        repo.findByUsernameForUpdate(username).ifPresent(user -> {
            int attempts = user.getFailedAttempts() + 1;
            if (attempts >= maxAttempts) {
                user.setLockedUntil(Instant.now().plus(lockMinutes, ChronoUnit.MINUTES));
                user.setFailedAttempts(0);
                log.warn("account locked after {} failed logins: {}", maxAttempts, username);
            } else {
                user.setFailedAttempts(attempts);
            }
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reset(String username) {
        repo.findByUsernameForUpdate(username).ifPresent(user -> {
            if (user.getFailedAttempts() != 0 || user.getLockedUntil() != null) {
                user.setFailedAttempts(0);
                user.setLockedUntil(null);
            }
        });
    }
}