package com.bank.mobileapp.otp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OtpDeliveryListener {

    private static final Logger log = LoggerFactory.getLogger(OtpDeliveryListener.class);

    private final OtpSender sender;

    public OtpDeliveryListener(OtpSender sender) {
        this.sender = sender;
    }

    // AFTER_COMMIT: only runs if the code was really saved. If the transaction rolls back
    // (for example a 429), no email is sent.
    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOtpIssued(OtpIssuedEvent event) {
        try {
            sender.send(event.destination(), event.code());
        } catch (Exception e) {
            // the customer already got "a code was sent", so we can only log it (never the code)
            log.error("could not deliver the verification code to {}", mask(event.destination()), e);
        }
    }

    private String mask(String email) {
        int at = email.indexOf('@');
        return at <= 1 ? "***" : email.charAt(0) + "***" + email.substring(at);
    }
}