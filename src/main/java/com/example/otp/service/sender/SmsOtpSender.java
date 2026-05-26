package com.example.otp.service.sender;

import com.cloudhopper.smpp.SmppBindType;
import com.cloudhopper.smpp.SmppSession;
import com.cloudhopper.smpp.SmppSessionConfiguration;
import com.cloudhopper.smpp.impl.DefaultSmppClient;
import com.cloudhopper.smpp.impl.DefaultSmppSessionHandler;
import com.cloudhopper.smpp.pdu.SubmitSm;
import com.cloudhopper.smpp.type.Address;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component("SMS")
public class SmsOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(SmsOtpSender.class);

    @Value("${app.smpp.host}")
    private String host;

    @Value("${app.smpp.port}")
    private int port;

    @Value("${app.smpp.system-id}")
    private String systemId;

    @Value("${app.smpp.password}")
    private String password;

    @Value("${app.smpp.source-addr:OTPService}")
    private String sourceAddr;

    @Override
    public void send(String phoneNumber, String code, String operationId) {
        DefaultSmppClient client = new DefaultSmppClient();
        SmppSession session = null;
        try {
            SmppSessionConfiguration config = new SmppSessionConfiguration();
            config.setType(SmppBindType.TRANSCEIVER);
            config.setHost(host);
            config.setPort(port);
            config.setSystemId(systemId);
            config.setPassword(password);

            session = client.bind(config, new DefaultSmppSessionHandler());

            SubmitSm submit = new SubmitSm();
            submit.setSourceAddress(new Address((byte) 0x05, (byte) 0x00, sourceAddr));
            submit.setDestAddress(new Address((byte) 0x01, (byte) 0x01, phoneNumber));
            submit.setShortMessage(("Код: " + code).getBytes(StandardCharsets.UTF_8));

            session.submit(submit, 10_000);
            log.info("OTP code sent via SMS to {}, operationId={}", phoneNumber, operationId);
        } catch (Exception e) {
            log.error("Failed to send SMS to {}: {}", phoneNumber, e.getMessage(), e);
            throw new RuntimeException("SMS delivery failed: " + e.getMessage(), e);
        } finally {
            if (session != null && session.isBound()) {
                session.unbind(5_000);
                session.close();
            }
            client.destroy();
        }
    }
}
