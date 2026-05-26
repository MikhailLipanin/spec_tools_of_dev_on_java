package com.example.otp.service;

import com.example.otp.dao.OtpDao;
import com.example.otp.model.OtpCode;
import com.example.otp.model.OtpConfig;
import com.example.otp.service.sender.OtpSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);

    private final OtpDao otpDao;
    private final OtpConfigService otpConfigService;
    private final Map<String, OtpSender> senders;

    private static final SecureRandom RANDOM = new SecureRandom();

    public OtpService(OtpDao otpDao,
                      OtpConfigService otpConfigService,
                      Map<String, OtpSender> senders) {
        this.otpDao = otpDao;
        this.otpConfigService = otpConfigService;
        this.senders = senders;
    }

    public void generateAndSend(Long userId, String operationId, String channel, String destination) {
        OtpConfig config = otpConfigService.getConfig();
        String code = generateCode(config.getCodeLength());

        OtpCode otp = new OtpCode();
        otp.setUserId(userId);
        otp.setOperationId(operationId);
        otp.setCode(code);
        otp.setStatus("ACTIVE");
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        otp.setCreatedAt(now);
        otp.setExpiresAt(now.plusSeconds(config.getTtlSeconds()));

        otpDao.save(otp);
        log.info("Generated OTP for userId={}, operationId={}, channel={}", userId, operationId, channel);

        String normalizedChannel = channel.toUpperCase();
        OtpSender sender = senders.get(normalizedChannel);
        if (sender == null) {
            throw new IllegalArgumentException("Unknown channel: " + channel
                    + ". Supported: EMAIL, SMS, TELEGRAM, FILE");
        }

        String dest = "FILE".equals(normalizedChannel) ? "" : destination;
        sender.send(dest, code, operationId);
    }

    public boolean validate(String operationId, String code) {
        Optional<OtpCode> otpOpt = otpDao.findActiveByOperationIdAndCode(operationId, code);
        if (otpOpt.isEmpty()) {
            log.warn("OTP validation failed: no active or non-expired code for operationId={}", operationId);
            return false;
        }
        otpDao.markAsUsed(otpOpt.get().getId());
        log.info("OTP validated successfully for operationId={}", operationId);
        return true;
    }

    private String generateCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }
}
