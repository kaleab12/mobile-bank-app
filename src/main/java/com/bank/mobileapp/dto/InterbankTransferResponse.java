package com.bank.mobileapp.dto;

import java.math.BigDecimal;

public record InterbankTransferResponse(String status, String message, String reference,
                                        BigDecimal fee, BigDecimal balance) {}