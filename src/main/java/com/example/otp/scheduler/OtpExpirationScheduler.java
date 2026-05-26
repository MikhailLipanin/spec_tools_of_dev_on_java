package com.example.otp.scheduler;

import com.example.otp.dao.OtpDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OtpExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(OtpExpirationScheduler.class);

    private final OtpDao otpDao;

    public OtpExpirationScheduler(OtpDao otpDao) {
        this.otpDao = otpDao;
    }

    @Scheduled(fixedDelay = 30_000)
    public void expireOldCodes() {
        int count = otpDao.expireOldCodes();
        if (count > 0) {
            log.info("Expiration job: marked {} OTP code(s) as EXPIRED", count);
        } else {
            log.debug("Expiration job: no expired codes found");
        }
    }
}
