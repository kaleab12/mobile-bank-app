package com.bank.mobileapp.gateway.dev;

import com.bank.mobileapp.gateway.AirtimeGateway;
import com.bank.mobileapp.gateway.GatewayResult;
import com.bank.mobileapp.gateway.GatewayStatus;
import com.bank.mobileapp.gateway.PhoneLine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

// DEVELOPMENT ONLY: pretends to be a telecom. REQUIRES_NEW on purpose: the telecom's records
// are saved in their own transaction, independent from ours, like a real outside system.
@Component
@ConditionalOnProperty(name = "app.gateways", havingValue = "dev", matchIfMissing = true)
public class DevAirtimeGateway implements AirtimeGateway {

    private final DevTelecomOperatorRepo operatorRepo;
    private final DevPhoneLineRepo lineRepo;
    private final DevAirtimeTopupRepo topupRepo;
    private final long settleSeconds;

    public DevAirtimeGateway(DevTelecomOperatorRepo operatorRepo,
                             DevPhoneLineRepo lineRepo,
                             DevAirtimeTopupRepo topupRepo,
                             @Value("${app.airtime.dev-settle-seconds}") long settleSeconds) {
        this.operatorRepo = operatorRepo;
        this.lineRepo = lineRepo;
        this.topupRepo = topupRepo;
        this.settleSeconds = settleSeconds;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PhoneLine> lookupLine(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.length() < 2) {
            return Optional.empty();
        }
        return operatorRepo.findByNumberPrefix(phoneNumber.substring(0, 2)).flatMap(operator ->
                lineRepo.findByPhoneNumber(phoneNumber)
                        .map(line -> new PhoneLine(operator.getName(), phoneNumber)));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GatewayResult topUp(String reference, String phoneNumber, BigDecimal amount) {
        // the same reference never tops up twice
        Optional<DevAirtimeTopup> existing = topupRepo.findByReference(reference);
        if (existing.isPresent()) {
            return toResult(existing.get());
        }

        DevPhoneLine line = lineRepo.findForUpdate(phoneNumber).orElse(null);

        DevAirtimeTopup topup = new DevAirtimeTopup();
        topup.setReference(reference);
        topup.setPhoneNumber(phoneNumber);
        topup.setAmount(amount);
        topup.setCreatedAt(Instant.now());

        if (line == null || line.getBehavior() == DevLineBehavior.FAIL) {
            topup.setStatus(DevTopupStatus.FAILED);
            topupRepo.save(topup);
            return new GatewayResult(GatewayStatus.FAILED, "the telecom refused the top-up");
        }
        if (line.getBehavior() == DevLineBehavior.TIMEOUT || line.getBehavior() == DevLineBehavior.TIMEOUT_FAIL) {
            topup.setStatus(DevTopupStatus.PROCESSING);
            topupRepo.save(topup);
            return new GatewayResult(GatewayStatus.UNKNOWN, "no answer from the telecom");
        }

        line.setAirtimeBalance(line.getAirtimeBalance().add(amount));
        topup.setStatus(DevTopupStatus.SUCCESS);
        topupRepo.save(topup);
        return new GatewayResult(GatewayStatus.SUCCESS, "airtime added");
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GatewayResult status(String reference) {
        Optional<DevAirtimeTopup> found = topupRepo.findByReference(reference);
        if (found.isEmpty()) {
            return new GatewayResult(GatewayStatus.NOT_FOUND, "the telecom never got this top-up");
        }
        DevAirtimeTopup topup = found.get();

        if (topup.getStatus() == DevTopupStatus.PROCESSING) {
            if (topup.getCreatedAt().plusSeconds(settleSeconds).isAfter(Instant.now())) {
                return new GatewayResult(GatewayStatus.UNKNOWN, "still processing");
            }
            DevPhoneLine line = lineRepo.findForUpdate(topup.getPhoneNumber()).orElse(null);
            if (line != null && line.getBehavior() == DevLineBehavior.TIMEOUT) {
                line.setAirtimeBalance(line.getAirtimeBalance().add(topup.getAmount()));
                topup.setStatus(DevTopupStatus.SUCCESS);
            } else {
                topup.setStatus(DevTopupStatus.FAILED);
            }
        }
        return toResult(topup);
    }

    private GatewayResult toResult(DevAirtimeTopup t) {
        return switch (t.getStatus()) {
            case SUCCESS -> new GatewayResult(GatewayStatus.SUCCESS, "airtime added");
            case FAILED -> new GatewayResult(GatewayStatus.FAILED, "the telecom refused the top-up");
            case PROCESSING -> new GatewayResult(GatewayStatus.UNKNOWN, "still processing");
        };
    }
}