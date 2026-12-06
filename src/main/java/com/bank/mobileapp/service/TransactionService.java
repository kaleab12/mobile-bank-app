package com.bank.mobileapp.service;

import com.bank.mobileapp.dto.PageResponse;
import com.bank.mobileapp.dto.TransactionResponse;
import com.bank.mobileapp.exception.AccountNotFoundException;
import com.bank.mobileapp.exception.InvalidInputException;
import com.bank.mobileapp.model.TransactionStatus;
import com.bank.mobileapp.model.TransactionType;
import com.bank.mobileapp.model.Transactions;
import com.bank.mobileapp.repository.MobileBankRepo;
import com.bank.mobileapp.repository.TransactionsRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

@Service
public class TransactionService {

    private static final ZoneId ZONE = ZoneId.of("Africa/Addis_Ababa");
    private static final int MAX_PAGE_SIZE = 50;

    private final TransactionsRepo transactionsRepo;
    private final MobileBankRepo mobileBankRepo;

    public TransactionService(TransactionsRepo transactionsRepo, MobileBankRepo mobileBankRepo) {
        this.transactionsRepo = transactionsRepo;
        this.mobileBankRepo = mobileBankRepo;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Transactions record(String accountNumber,
                               TransactionType type,
                               BigDecimal amount,
                               BigDecimal fee,
                               BigDecimal balanceAfter,
                               String counterpartyAccount,
                               String reference,
                               TransactionStatus status,
                               String description) {
        Transactions t = new Transactions();
        t.setAccountNumber(accountNumber);
        t.setType(type);
        t.setAmount(amount);
        t.setFee(fee == null ? BigDecimal.ZERO : fee);
        t.setBalanceAfter(balanceAfter);
        t.setCounterpartyAccount(counterpartyAccount);
        t.setReference(reference);
        t.setStatus(status);
        t.setDescription(description);
        t.setCreatedAt(Instant.now());
        return transactionsRepo.save(t);
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> history(String username, int page, int size,
                                                     String type, String from, String to) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidInputException("invaild input");
        }

        String account = mobileBankRepo.findByUsername(username)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"))
                .getMainBank().getAccountNumber();

        Instant fromInstant = Instant.EPOCH;
        Instant toInstant = LocalDate.now(ZONE).plusDays(1).atStartOfDay(ZONE).toInstant();
        try {
            if (from != null && !from.isBlank()) {
                fromInstant = LocalDate.parse(from.trim()).atStartOfDay(ZONE).toInstant();
            }
            if (to != null && !to.isBlank()) {
                toInstant = LocalDate.parse(to.trim()).plusDays(1).atStartOfDay(ZONE).toInstant();
            }
        } catch (DateTimeParseException e) {
            throw new InvalidInputException("invaild input");
        }
        if (!fromInstant.isBefore(toInstant)) {
            throw new InvalidInputException("invaild input");
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        Page<Transactions> result;
        if (type == null || type.isBlank()) {
            result = transactionsRepo.search(account, fromInstant, toInstant, pageable);
        } else {
            TransactionType parsed;
            try {
                parsed = TransactionType.valueOf(type.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new InvalidInputException("invaild input");
            }
            result = transactionsRepo.searchByType(account, parsed, fromInstant, toInstant, pageable);
        }

        return new PageResponse<>(
                result.getContent().stream().map(TransactionResponse::from).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }
}