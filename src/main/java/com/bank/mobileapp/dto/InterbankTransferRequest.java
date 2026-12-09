package com.bank.mobileapp.dto;

public record InterbankTransferRequest(String bankCode, String toAccount, String amount) {}