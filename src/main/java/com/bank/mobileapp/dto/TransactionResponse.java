package com.bank.mobileapp.dto;

import com.bank.mobileapp.model.TransactionStatus;
import com.bank.mobileapp.model.TransactionType;
import com.bank.mobileapp.model.Transactions;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
        Long id,
        TransactionType type,
        BigDecimal amount,
        BigDecimal fee,
        BigDecimal balanceAfter,
        String counterpartyAccount,
        String reference,
        TransactionStatus status,
        String description,
        Instant createdAt) {

    public static TransactionResponse from(Transactions t) {
        return new TransactionResponse(
                t.getId(), t.getType(), t.getAmount(), t.getFee(), t.getBalanceAfter(),
                t.getCounterpartyAccount(), t.getReference(), t.getStatus(),
                t.getDescription(), t.getCreatedAt());
    }
}