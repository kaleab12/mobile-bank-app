package com.bank.mobileapp.dto;

public record InterbankLookupResponse(String bankCode, String bankName,
                                      String accountNumber, String holderName) {}