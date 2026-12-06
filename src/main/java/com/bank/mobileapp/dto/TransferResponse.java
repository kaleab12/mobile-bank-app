package com.bank.mobileapp.dto;

import java.math.BigDecimal;

public record TransferResponse(String message, String reference, BigDecimal balance) {}