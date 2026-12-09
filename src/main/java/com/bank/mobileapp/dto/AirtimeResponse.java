package com.bank.mobileapp.dto;

import java.math.BigDecimal;

public record AirtimeResponse(String status, String message, String reference, BigDecimal balance) {}