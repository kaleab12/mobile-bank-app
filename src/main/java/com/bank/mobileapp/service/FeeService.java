package com.bank.mobileapp.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class FeeService {

    private static final BigDecimal TIER1_LIMIT = new BigDecimal("1000");
    private static final BigDecimal TIER2_LIMIT = new BigDecimal("10000");

    private final BigDecimal feeUpTo1000;
    private final BigDecimal feeUpTo10000;
    private final BigDecimal feeAbove;

    public FeeService(@Value("${app.interbank.fee-up-to-1000}") BigDecimal feeUpTo1000,
                      @Value("${app.interbank.fee-up-to-10000}") BigDecimal feeUpTo10000,
                      @Value("${app.interbank.fee-above}") BigDecimal feeAbove) {
        this.feeUpTo1000 = feeUpTo1000;
        this.feeUpTo10000 = feeUpTo10000;
        this.feeAbove = feeAbove;
    }

    // up to 1,000 birr: 5 | above 1,000 up to 10,000: 10 | above 10,000: 15
    public BigDecimal feeFor(BigDecimal amount) {
        BigDecimal fee;
        if (amount.compareTo(TIER1_LIMIT) <= 0) {
            fee = feeUpTo1000;
        } else if (amount.compareTo(TIER2_LIMIT) <= 0) {
            fee = feeUpTo10000;
        } else {
            fee = feeAbove;
        }
        return fee.setScale(2);
    }
}