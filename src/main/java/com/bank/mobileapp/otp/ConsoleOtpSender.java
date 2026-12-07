package com.bank.mobileapp.otp;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// DEVELOPMENT ONLY: prints the code in the console instead of sending it
@Component
@ConditionalOnProperty(name = "app.otp.sender", havingValue = "console", matchIfMissing = true)
public class ConsoleOtpSender implements OtpSender {

    @Override
    public void send(String destination, String code) {
        System.out.println("[" + Thread.currentThread().getName() + "] OTP for " + destination + " is " + code);
    }
}