package com.bank.mobileapp.gateway;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

// The app only knows this interface. Today a fake class implements it, later a real provider.
public interface InterbankGateway {

    List<BankInfo> banks();

    Optional<AccountHolder> lookupAccount(String bankCode, String accountNumber);

    // reference makes the call idempotent: the same reference never sends money twice
    GatewayResult send(String reference, String bankCode, String accountNumber, BigDecimal amount);

    // asks the other side what happened to an earlier send
    GatewayResult status(String reference);
}