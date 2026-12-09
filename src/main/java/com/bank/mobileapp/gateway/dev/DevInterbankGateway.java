package com.bank.mobileapp.gateway.dev;

import com.bank.mobileapp.gateway.AccountHolder;
import com.bank.mobileapp.gateway.BankInfo;
import com.bank.mobileapp.gateway.GatewayResult;
import com.bank.mobileapp.gateway.GatewayStatus;
import com.bank.mobileapp.gateway.InterbankGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

// DEVELOPMENT ONLY: pretends to be other banks. REQUIRES_NEW on purpose: the other bank's
// records are saved in their own transaction, independent from ours, like a real outside system.
@Component
@ConditionalOnProperty(name = "app.gateways", havingValue = "dev", matchIfMissing = true)
public class DevInterbankGateway implements InterbankGateway {

    private final DevBankRepo bankRepo;
    private final DevBankAccountRepo accountRepo;
    private final DevInterbankTransferRepo transferRepo;
    private final long settleSeconds;

    public DevInterbankGateway(DevBankRepo bankRepo,
                                DevBankAccountRepo accountRepo,
                                DevInterbankTransferRepo transferRepo,
                                @Value("${app.dev-gateway.settle-seconds}") long settleSeconds) {
        this.bankRepo = bankRepo;
        this.accountRepo = accountRepo;
        this.transferRepo = transferRepo;
        this.settleSeconds = settleSeconds;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BankInfo> banks() {
        return bankRepo.findAll().stream().map(b -> new BankInfo(b.getCode(), b.getName())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccountHolder> lookupAccount(String bankCode, String accountNumber) {
        return bankRepo.findById(bankCode).flatMap(bank ->
                accountRepo.findByBankCodeAndAccountNumber(bankCode, accountNumber)
                        .map(a -> new AccountHolder(bank.getName(), a.getHolderName(), accountNumber)));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GatewayResult send(String reference, String bankCode, String accountNumber, BigDecimal amount) {
        // the same reference never sends money twice
        Optional<DevInterbankTransfer> existing = transferRepo.findByReference(reference);
        if (existing.isPresent()) {
            return toResult(existing.get());
        }

        DevBankAccount account = accountRepo.findForUpdate(bankCode, accountNumber).orElse(null);

        DevInterbankTransfer transfer = new DevInterbankTransfer();
        transfer.setReference(reference);
        transfer.setBankCode(bankCode);
        transfer.setAccountNumber(accountNumber);
        transfer.setAmount(amount);
        transfer.setCreatedAt(Instant.now());

        if (account == null || account.getBehavior() == DevBehavior.FAIL) {
            transfer.setStatus(DevTransferStatus.FAILED);
            transferRepo.save(transfer);
            return new GatewayResult(GatewayStatus.FAILED, "the receiving bank refused the transfer");
        }
        if (account.getBehavior() == DevBehavior.TIMEOUT || account.getBehavior() == DevBehavior.TIMEOUT_FAIL) {
            transfer.setStatus(DevTransferStatus.PROCESSING);
            transferRepo.save(transfer);
            return new GatewayResult(GatewayStatus.UNKNOWN, "no answer from the receiving bank");
        }

        account.setBalance(account.getBalance().add(amount));
        transfer.setStatus(DevTransferStatus.SUCCESS);
        transferRepo.save(transfer);
        return new GatewayResult(GatewayStatus.SUCCESS, "received");
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GatewayResult status(String reference) {
        Optional<DevInterbankTransfer> found = transferRepo.findByReference(reference);
        if (found.isEmpty()) {
            return new GatewayResult(GatewayStatus.NOT_FOUND, "the receiving bank never got this transfer");
        }
        DevInterbankTransfer transfer = found.get();

        if (transfer.getStatus() == DevTransferStatus.PROCESSING) {
            if (transfer.getCreatedAt().plusSeconds(settleSeconds).isAfter(Instant.now())) {
                return new GatewayResult(GatewayStatus.UNKNOWN, "still processing");
            }
            DevBankAccount account = accountRepo
                    .findForUpdate(transfer.getBankCode(), transfer.getAccountNumber()).orElse(null);
            if (account != null && account.getBehavior() == DevBehavior.TIMEOUT) {
                account.setBalance(account.getBalance().add(transfer.getAmount()));
                transfer.setStatus(DevTransferStatus.SUCCESS);
            } else {
                transfer.setStatus(DevTransferStatus.FAILED);
            }
        }
        return toResult(transfer);
    }

    private GatewayResult toResult(DevInterbankTransfer t) {
        return switch (t.getStatus()) {
            case SUCCESS -> new GatewayResult(GatewayStatus.SUCCESS, "received");
            case FAILED -> new GatewayResult(GatewayStatus.FAILED, "the receiving bank refused the transfer");
            case PROCESSING -> new GatewayResult(GatewayStatus.UNKNOWN, "still processing");
        };
    }
}