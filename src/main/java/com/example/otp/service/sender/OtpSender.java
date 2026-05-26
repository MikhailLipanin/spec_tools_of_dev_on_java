package com.example.otp.service.sender;

public interface OtpSender {

    void send(String destination, String code, String operationId);
}
