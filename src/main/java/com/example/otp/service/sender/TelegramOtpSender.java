package com.example.otp.service.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component("TELEGRAM")
public class TelegramOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(TelegramOtpSender.class);

    private static final String TELEGRAM_API = "https://api.telegram.org/bot%s/sendMessage";

    @Value("${app.telegram.bot-token}")
    private String botToken;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public void send(String chatId, String code, String operationId) {
        String url = String.format(TELEGRAM_API, botToken);
        String text = "Ваш код подтверждения: *" + code + "*\nОперация: `" + operationId + "`";

        Map<String, Object> body = Map.of(
                "chat_id", chatId,
                "text", text,
                "parse_mode", "Markdown"
        );

        try {
            restTemplate.postForObject(url, body, String.class);
            log.info("OTP code sent via Telegram to chatId={}, operationId={}", chatId, operationId);
        } catch (Exception e) {
            log.error("Failed to send Telegram message to chatId={}: {}", chatId, e.getMessage(), e);
            throw new RuntimeException("Telegram delivery failed: " + e.getMessage(), e);
        }
    }
}
