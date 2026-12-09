package com.bank.mobileapp.service;

import com.bank.mobileapp.dto.InterbankLookupResponse;
import com.bank.mobileapp.dto.InterbankTransferRequest;
import com.bank.mobileapp.dto.InterbankTransferResponse;
import com.bank.mobileapp.exception.AccountNotFoundException;
import com.bank.mobileapp.exception.InvalidInputException;
import com.bank.mobileapp.gateway.AccountHolder;
import com.bank.mobileapp.gateway.BankInfo;
import com.bank.mobileapp.gateway.GatewayResult;
import com.bank.mobileapp.gateway.GatewayStatus;
import com.bank.mobileapp.gateway.InterbankGateway;
import com.bank.mobileapp.model.TransactionStatus;
import com.bank.mobileapp.model.Transactions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

// NOT @Transactional on purpose: the call to the other bank must not hold a database transaction.
@Service
public class InterbankService {

    private static final Logger log = LoggerFactory.getLogger(InterbankService.class);

    // up to 32 characters, so "<account>-<key>_REV" always fits the 50-character reference column
    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9-]{8,32}$");
    private static final Pattern BANK = Pattern.compile("^[A-Z]{2,5}$");
    private static final Pattern ACCOUNT = Pattern.compile("^\\d{6,20}$");

    private final InterbankGateway gateway;
    private final InterbankLedgerService ledger;

    public InterbankService(InterbankGateway gateway, InterbankLedgerService ledger) {
        this.gateway = gateway;
        this.ledger = ledger;
    }

    public List<BankInfo> banks() {
        return gateway.banks();
    }

    public InterbankLookupResponse lookup(String bankCode, String account) {
        String bank = normalizeBank(bankCode);
        String number = normalizeAccount(account);
        AccountHolder holder = gateway.lookupAccount(bank, number)
                .orElseThrow(() -> new AccountNotFoundException("account not found"));
        return new InterbankLookupResponse(bank, holder.bankName(), number, holder.holderName());
    }

    public InterbankTransferResponse transfer(String username, String key, InterbankTransferRequest request) {
        if (request == null || key == null || !KEY.matcher(key).matches()) {
            throw new InvalidInputException("invaild input");
        }
        BigDecimal amount = AmountParser.parse(request.amount());
        String bankCode = normalizeBank(request.bankCode());
        String toAccount = normalizeAccount(request.toAccount());

        // name enquiry first: no money is touched if the receiver does not exist
        AccountHolder holder = gateway.lookupAccount(bankCode, toAccount)
                .orElseThrow(() -> new AccountNotFoundException("account not found"));
        String description = holder.holderName() + " at " + holder.bankName();

        // step 1: debit and save as PENDING (own transaction)
        InterbankLedgerService.Reservation reservation =
                ledger.reserve(username, key, bankCode, toAccount, amount, description);
        Transactions row = reservation.row();
        if (!reservation.created()) {
            return toResponse(row);   // a repeated request: report the first result
        }

        // step 2: call the other bank (NO transaction open)
        GatewayResult result;
        try {
            result = gateway.send(row.getReference(), bankCode, toAccount, amount);
        } catch (Exception e) {
            log.warn("interbank call failed for {}: {}", row.getReference(), e.getMessage());
            result = new GatewayResult(GatewayStatus.UNKNOWN, "no answer");
        }

        // step 3: apply the answer (own transaction)
        return toResponse(ledger.complete(row.getReference(), row.getAccountNumber(), result));
    }

    private InterbankTransferResponse toResponse(Transactions row) {
        TransactionStatus status = row.getStatus();
        if (status == TransactionStatus.SUCCESS) {
            String message = "you account " + row.getAccountNumber() + " was debited with "
                    + row.getAmount().toPlainString() + " and a fee of " + row.getFee().toPlainString()
                    + " and sent to " + row.getDescription()
                    + " your current balance is " + row.getBalanceAfter().toPlainString();
            return new InterbankTransferResponse("SUCCESS", message, row.getReference(),
                    row.getFee(), row.getBalanceAfter());
        }
        if (status == TransactionStatus.PENDING) {
            return new InterbankTransferResponse("PENDING", "your transaction is pending",
                    row.getReference(), row.getFee(), row.getBalanceAfter());
        }
        // REVERSED (or FAILED): the money went back, so the balance is what it was before
        BigDecimal restored = row.getBalanceAfter().add(row.getAmount()).add(row.getFee());
        return new InterbankTransferResponse("REVERSED", "the transfer failed and your money was returned",
                row.getReference(), row.getFee(), restored);
    }

    private String normalizeBank(String bankCode) {
        String bank = bankCode == null ? "" : bankCode.trim().toUpperCase();
        if (!BANK.matcher(bank).matches()) {
            throw new InvalidInputException("invaild input");
        }
        return bank;
    }

    private String normalizeAccount(String account) {
        String number = account == null ? "" : account.trim();
        if (!ACCOUNT.matcher(number).matches()) {
            throw new InvalidInputException("invaild input");
        }
        return number;
    }
}