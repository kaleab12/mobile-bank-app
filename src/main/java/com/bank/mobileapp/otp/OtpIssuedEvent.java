package com.bank.mobileapp.otp;

// carries the plain code only from OtpService to the sender, in memory, for a moment
public record OtpIssuedEvent(String destination, String code) {

    // so the code can never be written to a log by accident
    @Override
    public String toString() {
        return "OtpIssuedEvent[destination=" + destination + ", code=******]";
    }
}