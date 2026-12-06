package com.bank.mobileapp.service;

import com.bank.mobileapp.exception.InvalidAmountException;
import com.bank.mobileapp.exception.InvalidInputException;

import java.math.BigDecimal;

public final class AmountParser {

    private AmountParser() {}

    // not a number -> "invaild input"; zero, negative or more than 2 decimals -> "insert valid number"
    public static BigDecimal parse(String input) {
        if (input == null || input.isBlank() || input.length() > 50) {
            throw new InvalidInputException("invaild input");
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(input.trim());
        } catch (NumberFormatException e) {
            throw new InvalidInputException("invaild input");
        }
        // scale < 0 rejects scientific notation such as 1E+3
        if (amount.signum() <= 0 || amount.scale() > 2 || amount.scale() < 0) {
            throw new InvalidAmountException("insert valid number");
        }
        return amount.setScale(2);
    }
}