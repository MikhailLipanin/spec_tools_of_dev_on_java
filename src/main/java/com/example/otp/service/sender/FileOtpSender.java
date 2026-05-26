package com.example.otp.service.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component("FILE")
public class FileOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(FileOtpSender.class);

    private static final String FILE_PATH = "otp_codes.txt";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public void send(String destination, String code, String operationId) {
        String entry = "[" + LocalDateTime.now().format(FORMATTER) + "] "
                + "operationId=" + operationId + " "
                + "code=" + code
                + System.lineSeparator();
        try {
            Files.writeString(Path.of(FILE_PATH), entry,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
            log.info("OTP code written to file, operationId={}", operationId);
        } catch (IOException e) {
            log.error("Failed to write OTP to file: {}", e.getMessage(), e);
            throw new RuntimeException("File delivery failed: " + e.getMessage(), e);
        }
    }
}
