package com.bank.mobileapp.otp;

public interface OtpSender {
    void send(String destination, String code);
}