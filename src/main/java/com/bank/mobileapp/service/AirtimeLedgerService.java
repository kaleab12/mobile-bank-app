package com.bank.mobileapp.service;

import com.bank.mobileapp.exception.AccountNotFoundException;
import com.bank.mobileapp.exception.IdempotencyConflictException;
import com.bank.mobileapp.exception.InsufficientBalanceException;
import com.bank.mobileapp.exception.LimitExceededException;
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

// STEP 1 of an airtime purchase. Step 3 reuses InterbankLedgerService.complete (it is generic).
@Service
public class AirtimeLedgerService {

    private static final ZoneId ZONE = ZoneId.of("Africa/Addis_Ababa");
    private static final List<TransactionType> OUTGOING =
            List.of(TransactionType.TRANSFER_OUT, TransactionType.INTERBANK_OUT, TransactionType.AIRTIME);
    private static final List<TransactionStatus> COUNTED =
            List.of(TransactionStatus.SUCCESS, TransactionStatus.PENDING);

    private final MainBankRepo mainBankRepo;
    private final MobileBankRepo mobileBankRepo;
    private final TransactionsRepo transactionsRepo;
    private final TransactionService transactionService;
    private final BigDecimal dailyLimit;
    private final BigDecimal minBalance;

    public AirtimeLedgerService(MainBankRepo mainBankRepo,
                                MobileBankRepo mobileBankRepo,
                                TransactionsRepo transactionsRepo,
                                TransactionService transactionService,
                                @Value("${app.limits.daily}") BigDecimal dailyLimit,
                                @Value("${app.limits.min-balance-to-send}") BigDecimal minBalance) {
        this.mainBankRepo = mainBankRepo;
        this.mobileBankRepo = mobileBankRepo;
        this.transactionsRepo = transactionsRepo;
        this.transactionService = transactionService;
        this.dailyLimit = dailyLimit;
        this.minBalance = minBalance;
    }

    // the phone number the bank has on file for this customer
    @Transactional(readOnly = true)
    public String ownPhoneNumber(String username) {
        return mobileBankRepo.findByUsername(username)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"))
                .getMainBank().getPhoneNumber();
    }

    // take the amount from the customer and save the row as PENDING
    @Transactional
    public InterbankLedgerService.Reservation reserve(String username, String key, String phone,
                                                      BigDecimal amount, String description) {
        String fromAccount = mobileBankRepo.findAccountNumberByUsername(username)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"));
        MainBank sender = mainBankRepo.findByAccountNumberForUpdate(fromAccount)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"));

        String reference = fromAccount + "-" + key;

        // idempotency: the same key again returns the first result and takes no money
        Optional<Transactions> previous = transactionsRepo.findByReferenceAndAccountNumber(reference, fromAccount);
        if (previous.isPresent()) {
            Transactions p = previous.get();
            if (p.getAmount().compareTo(amount) != 0 || !phone.equals(p.getCounterpartyAccount())) {
                throw new IdempotencyConflictException("this request key was already used for a different request");
            }
            return new InterbankLedgerService.Reservation(false, p);
        }

        BigDecimal balance = sender.getBalance();
        if (balance.compareTo(minBalance) < 0) {
            throw new InsufficientBalanceException(
                    "your balance is less than " + minBalance.toPlainString() + " birr, you can't buy airtime");
        }
        if (amount.compareTo(balance) > 0) {
            throw new InsufficientBalanceException("you have insufficent balance");
        }

        Instant dayStart = LocalDate.now(ZONE).atStartOfDay(ZONE).toInstant();
        BigDecimal sentToday = transactionsRepo.sumOutgoing(fromAccount, OUTGOING, COUNTED, dayStart);
        if (sentToday == null) {
            sentToday = BigDecimal.ZERO;
        }
        if (sentToday.add(amount).compareTo(dailyLimit) > 0) {
            throw new LimitExceededException("limit exceeded");
        }

        sender.setBalance(balance.subtract(amount));
        Transactions row = transactionService.record(fromAccount, TransactionType.AIRTIME, amount,
                BigDecimal.ZERO, sender.getBalance(), phone, reference, TransactionStatus.PENDING, description);
        return new InterbankLedgerService.Reservation(true, row);
    }
}