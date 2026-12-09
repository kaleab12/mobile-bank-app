package com.bank.mobileapp.service;

import com.bank.mobileapp.gateway.GatewayResult;
import com.bank.mobileapp.gateway.InterbankGateway;
import com.bank.mobileapp.model.TransactionStatus;
import com.bank.mobileapp.model.TransactionType;
import com.bank.mobileapp.model.Transactions;
import com.bank.mobileapp.repository.TransactionsRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

// Asks the other bank about transfers that are still PENDING and finishes them.
// Single server only: with several servers, a shared lock would be needed.
@Component
public class PendingTransactionJob {

    private static final Logger log = LoggerFactory.getLogger(PendingTransactionJob.class);

    private final TransactionsRepo transactionsRepo;
    private final InterbankGateway gateway;
    private final InterbankLedgerService ledger;
    private final long minAgeSeconds;

    public PendingTransactionJob(TransactionsRepo transactionsRepo,
                                 InterbankGateway gateway,
                                 InterbankLedgerService ledger,
                                 @Value("${app.interbank.pending-min-age-seconds}") long minAgeSeconds) {
        this.transactionsRepo = transactionsRepo;
        this.gateway = gateway;
        this.ledger = ledger;
        this.minAgeSeconds = minAgeSeconds;
    }

    @Scheduled(fixedDelayString = "${app.interbank.job-interval-ms}")
    public void resolvePending() {
        // only rows older than the minimum age, so a request still in progress is never touched
        Instant cutoff = Instant.now().minusSeconds(minAgeSeconds);
        List<Transactions> pending = transactionsRepo.findByTypeAndStatusAndCreatedAtBefore(
                TransactionType.INTERBANK_OUT, TransactionStatus.PENDING, cutoff);

        for (Transactions row : pending) {
            try {
                GatewayResult result = gateway.status(row.getReference());
                Transactions done = ledger.complete(row.getReference(), row.getAccountNumber(), result);
                if (done.getStatus() != TransactionStatus.PENDING) {
                    log.info("pending transaction {} is now {}", row.getReference(), done.getStatus());
                }
            } catch (Exception e) {
                log.error("could not resolve pending transaction {}", row.getReference(), e);
            }
        }
    }
}