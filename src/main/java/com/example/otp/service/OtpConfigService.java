package com.example.otp.service;

import com.example.otp.dao.OtpConfigDao;
import com.example.otp.model.OtpConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class OtpConfigService {

    private static final Logger log = LoggerFactory.getLogger(OtpConfigService.class);

    private final OtpConfigDao otpConfigDao;

    public OtpConfigService(OtpConfigDao otpConfigDao) {
        this.otpConfigDao = otpConfigDao;
    }

    public OtpConfig getConfig() {
        return otpConfigDao.get();
    }

    public void updateConfig(int codeLength, int ttlSeconds) {
        if (codeLength < 4 || codeLength > 12) {
            throw new IllegalArgumentException("Code length must be between 4 and 12");
        }
        if (ttlSeconds < 30 || ttlSeconds > 86400) {
            throw new IllegalArgumentException("TTL must be between 30 and 86400 seconds");
        }
        otpConfigDao.update(codeLength, ttlSeconds);
        log.info("OTP config updated: codeLength={}, ttlSeconds={}", codeLength, ttlSeconds);
    }
}
