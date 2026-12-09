package com.bank.mobileapp.gateway.dev;

public enum DevLineBehavior {
    NORMAL,        // succeeds at once
    FAIL,          // refuses at once, to test the refund
    TIMEOUT,       // gives no answer, later turns out SUCCESS
    TIMEOUT_FAIL   // gives no answer, later turns out FAILED
}