package com.bank.mobileapp.dto;

import java.math.BigDecimal;

public record AccountInfoResponse(String username, String accountNumber, BigDecimal balance ) {
}
