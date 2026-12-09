package com.bank.mobileapp.gateway;

import java.math.BigDecimal;
import java.util.Optional;

// The app only knows this interface. Today a dev class implements it, later a real telecom.
public interface AirtimeGateway {

    Optional<PhoneLine> lookupLine(String phoneNumber);

    // reference makes the call idempotent: the same reference never tops up twice
    GatewayResult topUp(String reference, String phoneNumber, BigDecimal amount);

    // asks the telecom what happened to an earlier top-up
    GatewayResult status(String reference);
}