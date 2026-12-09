package com.bank.mobileapp.service;

import com.bank.mobileapp.exception.AccountNotFoundException;
import com.bank.mobileapp.exception.IdempotencyConflictException;
import com.bank.mobileapp.exception.InsufficientBalanceException;
import com.bank.mobileapp.exception.LimitExceededException;
import com.bank.mobileapp.gateway.GatewayResult;
import com.bank.mobileapp.model.MainBank;
import com.bank.mobileapp.model.TransactionStatus;
import com.bank.mobileapp.model.TransactionType;
import com.bank.mobileapp.model.Transactions;
import com.bank.mobileapp.repository.MainBankRepo;
import com.bank.mobileapp.repository.MobileBankRepo;
import com.bank.mobileapp.repository.TransactionsRepo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

// The two short database steps around the call to the other bank.
// They are separate methods on purpose, so the call to the other bank runs with NO open transaction.
@Service
public class InterbankLedgerService {

    private static final ZoneId ZONE = ZoneId.of("Africa/Addis_Ababa");
    private static final List<TransactionType> OUTGOING =
            List.of(TransactionType.TRANSFER_OUT, TransactionType.INTERBANK_OUT, TransactionType.AIRTIME);
    private static final List<TransactionStatus> COUNTED =
            List.of(TransactionStatus.SUCCESS, TransactionStatus.PENDING);

    public record Reservation(boolean created, Transactions row) {}

    private final MainBankRepo mainBankRepo;
    private final MobileBankRepo mobileBankRepo;
    private final TransactionsRepo transactionsRepo;
    private final TransactionService transactionService;
    private final FeeService feeService;
    private final BigDecimal dailyLimit;
    private final BigDecimal minBalanceToSend;

    public InterbankLedgerService(MainBankRepo mainBankRepo,
                                  MobileBankRepo mobileBankRepo,
                                  TransactionsRepo transactionsRepo,
                                  TransactionService transactionService,
                                  FeeService feeService,
                                  @Value("${app.limits.daily}") BigDecimal dailyLimit,
                                  @Value("${app.limits.min-balance-to-send}") BigDecimal minBalanceToSend) {
        this.mainBankRepo = mainBankRepo;
        this.mobileBankRepo = mobileBankRepo;
        this.transactionsRepo = transactionsRepo;
        this.transactionService = transactionService;
        this.feeService = feeService;
        this.dailyLimit = dailyLimit;
        this.minBalanceToSend = minBalanceToSend;
    }

    // STEP 1: check the rules, take amount + fee from the customer, save the row as PENDING
    @Transactional
    public Reservation reserve(String username, String key, String bankCode, String toAccount,
                               BigDecimal amount, String description) {
        String fromAccount = mobileBankRepo.findAccountNumberByUsername(username)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"));
        MainBank sender = mainBankRepo.findByAccountNumberForUpdate(fromAccount)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"));

        String reference = fromAccount + "-" + key;
        String counterparty = bankCode + ":" + toAccount;

        // idempotency: the same key again returns the first result and takes no money
        Optional<Transactions> previous = transactionsRepo.findByReferenceAndAccountNumber(reference, fromAccount);
        if (previous.isPresent()) {
            Transactions p = previous.get();
            if (p.getAmount().compareTo(amount) != 0 || !counterparty.equals(p.getCounterpartyAccount())) {
                throw new IdempotencyConflictException("this request key was already used for a different request");
            }
            return new Reservation(false, p);
        }

        BigDecimal fee = feeService.feeFor(amount);
        BigDecimal total = amount.add(fee);
        BigDecimal balance = sender.getBalance();

        if (balance.compareTo(minBalanceToSend) < 0) {
            throw new InsufficientBalanceException(
                    "your balance is less than " + minBalanceToSend.toPlainString() + " birr, you can't transfer");
        }
        if (total.compareTo(balance) > 0) {
            throw new InsufficientBalanceException("you have insufficent balance");
        }

        Instant dayStart = LocalDate.now(ZONE).atStartOfDay(ZONE).toInstant();
        BigDecimal sentToday = transactionsRepo.sumOutgoing(fromAccount, OUTGOING, COUNTED, dayStart);
        if (sentToday == null) {
            sentToday = BigDecimal.ZERO;
        }
        if (sentToday.add(total).compareTo(dailyLimit) > 0) {
            throw new LimitExceededException("limit exceeded");
        }

        sender.setBalance(balance.subtract(total));
        Transactions row = transactionService.record(fromAccount, TransactionType.INTERBANK_OUT, amount, fee,
                sender.getBalance(), counterparty, reference, TransactionStatus.PENDING, description);
        return new Reservation(true, row);
    }

    // STEP 3: apply what the other bank said. Safe to call twice: only a PENDING row changes.
    @Transactional
    public Transactions complete(String reference, String accountNumber, GatewayResult result) {
        MainBank sender = mainBankRepo.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"));
        Transactions row = transactionsRepo.findByReferenceAndAccountNumber(reference, accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("transaction not found"));

        if (row.getStatus() != TransactionStatus.PENDING) {
            return row;   // already resolved by another request or by the job
        }

        switch (result.status()) {
            case SUCCESS -> row.setStatus(TransactionStatus.SUCCESS);
            case FAILED, NOT_FOUND -> {
                // the other bank did not take the money: give amount + fee back
                BigDecimal total = row.getAmount().add(row.getFee());
                sender.setBalance(sender.getBalance().add(total));
                row.setStatus(TransactionStatus.REVERSED);
                transactionService.record(accountNumber, TransactionType.REVERSAL, total, BigDecimal.ZERO,
                        sender.getBalance(), row.getCounterpartyAccount(), reference + "_REV",
                        TransactionStatus.SUCCESS, row.getType() == TransactionType.AIRTIME
                                ? "reversal of a failed airtime purchase"
                                : "reversal of a failed interbank transfer");
            }
            case UNKNOWN -> {
                // no answer yet: stay PENDING, the scheduled job will ask again
            }
        }
        return row;
    }
}