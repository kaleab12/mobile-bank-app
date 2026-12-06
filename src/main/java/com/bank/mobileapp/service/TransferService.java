package com.bank.mobileapp.service;

import com.bank.mobileapp.dto.TransferRequest;
import com.bank.mobileapp.dto.TransferResponse;
import com.bank.mobileapp.exception.AccountNotFoundException;
import com.bank.mobileapp.exception.IdempotencyConflictException;
import com.bank.mobileapp.exception.InsufficientBalanceException;
import com.bank.mobileapp.exception.InvalidInputException;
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
import java.util.regex.Pattern;

@Service
public class TransferService {

    private static final ZoneId ZONE = ZoneId.of("Africa/Addis_Ababa");
    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9-]{8,36}$");
    private static final Pattern ACCOUNT = Pattern.compile("^\\d{10}$");
    private static final List<TransactionType> OUTGOING =
            List.of(TransactionType.TRANSFER_OUT, TransactionType.INTERBANK_OUT, TransactionType.AIRTIME);
    private static final List<TransactionStatus> COUNTED =
            List.of(TransactionStatus.SUCCESS, TransactionStatus.PENDING);

    private final MainBankRepo mainBankRepo;
    private final MobileBankRepo mobileBankRepo;
    private final TransactionsRepo transactionsRepo;
    private final TransactionService transactionService;
    private final BigDecimal dailyLimit;
    private final BigDecimal minBalanceToSend;

    public TransferService(MainBankRepo mainBankRepo,
                           MobileBankRepo mobileBankRepo,
                           TransactionsRepo transactionsRepo,
                           TransactionService transactionService,
                           @Value("${app.limits.daily}") BigDecimal dailyLimit,
                           @Value("${app.limits.min-balance-to-send}") BigDecimal minBalanceToSend) {
        this.mainBankRepo = mainBankRepo;
        this.mobileBankRepo = mobileBankRepo;
        this.transactionsRepo = transactionsRepo;
        this.transactionService = transactionService;
        this.dailyLimit = dailyLimit;
        this.minBalanceToSend = minBalanceToSend;
    }

    @Transactional
    public TransferResponse transfer(String username, String idempotencyKey, TransferRequest request) {
        // 1. input checks
        if (request == null || idempotencyKey == null || !KEY.matcher(idempotencyKey).matches()) {
            throw new InvalidInputException("invaild input");
        }
        BigDecimal amount = AmountParser.parse(request.amount());
        String toAccount = request.toAccount() == null ? "" : request.toAccount().trim();
        if (!ACCOUNT.matcher(toAccount).matches()) {
            throw new InvalidInputException("invaild input");
        }

        // 2. the sender comes from the token, never from the request
        String fromAccount = mobileBankRepo.findAccountNumberByUsername(username)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"));
        if (fromAccount.equals(toAccount)) {
            throw new InvalidInputException("you can't transfer to your own account");
        }

        // 3. lock both rows, always lowest account number first (prevents deadlocks)
        boolean senderFirst = fromAccount.compareTo(toAccount) < 0;
        MainBank first = lock(senderFirst ? fromAccount : toAccount);
        MainBank second = lock(senderFirst ? toAccount : fromAccount);
        MainBank sender = senderFirst ? first : second;
        MainBank receiver = senderFirst ? second : first;

        // 4. idempotency: the same key again returns the first result and moves no money
        String reference = fromAccount + "-" + idempotencyKey;
        Optional<Transactions> previous = transactionsRepo.findByReferenceAndAccountNumber(reference, fromAccount);
        if (previous.isPresent()) {
            Transactions p = previous.get();
            if (p.getAmount().compareTo(amount) != 0 || !toAccount.equals(p.getCounterpartyAccount())) {
                throw new IdempotencyConflictException("this request key was already used for a different request");
            }
            return response(fromAccount, amount, toAccount, p.getBalanceAfter(), reference);
        }

        // 5. balance rules, then limits
        BigDecimal balance = sender.getBalance();
        if (balance.compareTo(minBalanceToSend) < 0) {
            throw new InsufficientBalanceException(
                    "your balance is less than " + minBalanceToSend.toPlainString() + " birr, you can't transfer");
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

        // 6. move the money (the locked, managed rows are saved when the transaction commits)
        sender.setBalance(balance.subtract(amount));
        receiver.setBalance(receiver.getBalance().add(amount));

        // 7. two history rows, same reference
        transactionService.record(fromAccount, TransactionType.TRANSFER_OUT, amount, BigDecimal.ZERO,
                sender.getBalance(), toAccount, reference, TransactionStatus.SUCCESS,
                "transfer to " + toAccount);
        transactionService.record(toAccount, TransactionType.TRANSFER_IN, amount, BigDecimal.ZERO,
                receiver.getBalance(), fromAccount, reference, TransactionStatus.SUCCESS,
                "transfer from " + fromAccount);

        return response(fromAccount, amount, toAccount, sender.getBalance(), reference);
    }

    private MainBank lock(String accountNumber) {
        return mainBankRepo.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("account not found"));
    }

    private TransferResponse response(String from, BigDecimal amount, String to,
                                      BigDecimal balanceAfter, String reference) {
        String message = "you account " + from + " was debited with " + amount.toPlainString()
                + " and sent to " + to + " your current balance is " + balanceAfter.toPlainString();
        return new TransferResponse(message, reference, balanceAfter);
    }
}