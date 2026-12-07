package com.bank.mobileapp.otp;

import com.bank.mobileapp.exception.OtpDeliveryException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.otp.sender", havingValue = "email")
public class EmailOtpSender implements OtpSender {

    private final JavaMailSender mailSender;
    private final String from;

    public EmailOtpSender(JavaMailSender mailSender,
                          @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(String destination, String code) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(destination);
        // the code goes in the body only, never in the subject (subjects show on lock screens)
        message.setSubject("Your Mobile Bank verification code");
        message.setText("Your verification code is " + code + ".\n"
                + "It expires in 5 minutes and can be used once.\n"
                + "If you did not request it, ignore this email and never share this code with anyone.");
        try {
            mailSender.send(message);
        } catch (MailException e) {
            throw new OtpDeliveryException("could not send the code, try again later");
        }
    }
}