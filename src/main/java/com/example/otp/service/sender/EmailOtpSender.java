package com.example.otp.service.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component("EMAIL")
public class EmailOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(EmailOtpSender.class);

    private final JavaMailSender mailSender;

    @Value("${spring.mail.from:noreply@otp.local}")
    private String from;

    public EmailOtpSender(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void send(String to, String code, String operationId) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject("Код подтверждения операции " + operationId);
        message.setText("Ваш код подтверждения: " + code + "\n\nКод действует ограниченное время.");
        mailSender.send(message);
        log.info("OTP code sent via email to {}, operationId={}", to, operationId);
    }
}
