package com.bank.mobileapp.service;

import com.bank.mobileapp.dto.AirtimeLookupResponse;
import com.bank.mobileapp.dto.AirtimeRequest;
import com.bank.mobileapp.dto.AirtimeResponse;
import com.bank.mobileapp.exception.AccountNotFoundException;
import com.bank.mobileapp.exception.InvalidAmountException;
import com.bank.mobileapp.exception.InvalidInputException;
import com.bank.mobileapp.gateway.AirtimeGateway;
import com.bank.mobileapp.gateway.GatewayResult;
import com.bank.mobileapp.gateway.GatewayStatus;
import com.bank.mobileapp.gateway.PhoneLine;
import com.bank.mobileapp.model.TransactionStatus;
import com.bank.mobileapp.model.Transactions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.regex.Pattern;

// NOT @Transactional on purpose: the call to the telecom must not hold a database transaction.
@Service
public class AirtimeService {

    private static final Logger log = LoggerFactory.getLogger(AirtimeService.class);

    // up to 32 characters, so "<account>-<key>_REV" always fits the 50-character reference column
    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9-]{8,32}$");
    private static final Pattern PHONE = Pattern.compile("^0[79]\\d{8}$");

    private final AirtimeGateway gateway;
    private final AirtimeLedgerService airtimeLedger;
    private final InterbankLedgerService completionLedger;
    private final BigDecimal minAmount;
    private final BigDecimal maxAmount;

    public AirtimeService(AirtimeGateway gateway,
                          AirtimeLedgerService airtimeLedger,
                          InterbankLedgerService completionLedger,
                          @Value("${app.airtime.min}") BigDecimal minAmount,
                          @Value("${app.airtime.max}") BigDecimal maxAmount) {
        this.gateway = gateway;
        this.airtimeLedger = airtimeLedger;
        this.completionLedger = completionLedger;
        this.minAmount = minAmount;
        this.maxAmount = maxAmount;
    }

    public AirtimeLookupResponse lookup(String phone) {
        String number = normalizePhone(phone);
        PhoneLine line = gateway.lookupLine(number)
                .orElseThrow(() -> new AccountNotFoundException("phone number not found"));
        return new AirtimeLookupResponse(number, line.operatorName());
    }

    public AirtimeResponse buy(String username, String key, AirtimeRequest request) {
        if (request == null || key == null || !KEY.matcher(key).matches()) {
            throw new InvalidInputException("invaild input");
        }
        BigDecimal amount = AmountParser.parse(request.amount());
        if (amount.compareTo(minAmount) < 0 || amount.compareTo(maxAmount) > 0) {
            throw new InvalidAmountException("airtime must be between "
                    + minAmount.toPlainString() + " and " + maxAmount.toPlainString() + " birr");
        }

        // no phone number sent: use the one the bank has on file
        String phone = (request.phoneNumber() == null || request.phoneNumber().isBlank())
                ? airtimeLedger.ownPhoneNumber(username)
                : normalizePhone(request.phoneNumber());

        // check the number exists before touching any money
        PhoneLine line = gateway.lookupLine(phone)
                .orElseThrow(() -> new AccountNotFoundException("phone number not found"));
        String description = "airtime for " + phone + " (" + line.operatorName() + ")";

        // step 1: take the money, save as PENDING (own transaction)
        InterbankLedgerService.Reservation reservation =
                airtimeLedger.reserve(username, key, phone, amount, description);
        Transactions row = reservation.row();
        if (!reservation.created()) {
            return toResponse(row);   // a repeated request: report the first result
        }

        // step 2: call the telecom (NO transaction open)
        GatewayResult result;
        try {
            result = gateway.topUp(row.getReference(), phone, amount);
        } catch (Exception e) {
            log.warn("airtime call failed for {}: {}", row.getReference(), e.getMessage());
            result = new GatewayResult(GatewayStatus.UNKNOWN, "no answer");
        }

        // step 3: apply the answer (own transaction)
        return toResponse(completionLedger.complete(row.getReference(), row.getAccountNumber(), result));
    }

    private AirtimeResponse toResponse(Transactions row) {
        TransactionStatus status = row.getStatus();
        if (status == TransactionStatus.SUCCESS) {
            String message = "you account " + row.getAccountNumber() + " was debited with "
                    + row.getAmount().toPlainString() + " for airtime sent to " + row.getCounterpartyAccount()
                    + " your current balance is " + row.getBalanceAfter().toPlainString();
            return new AirtimeResponse("SUCCESS", message, row.getReference(), row.getBalanceAfter());
        }
        if (status == TransactionStatus.PENDING) {
            return new AirtimeResponse("PENDING", "your transaction is pending",
                    row.getReference(), row.getBalanceAfter());
        }
        // REVERSED: the money went back, so the balance is what it was before
        BigDecimal restored = row.getBalanceAfter().add(row.getAmount()).add(row.getFee());
        return new AirtimeResponse("REVERSED", "the airtime purchase failed and your money was returned",
                row.getReference(), restored);
    }

    private String normalizePhone(String phone) {
        String number = phone == null ? "" : phone.trim();
        if (!PHONE.matcher(number).matches()) {
            throw new InvalidInputException("invaild input");
        }
        return number;
    }
}