package com.bank.mobileapp.gateway.dev;

public enum DevBehavior {
    NORMAL,        // succeeds at once
    FAIL,          // refuses at once, to test the reversal
    TIMEOUT,       // gives no answer, later turns out SUCCESS
    TIMEOUT_FAIL   // gives no answer, later turns out FAILED
}