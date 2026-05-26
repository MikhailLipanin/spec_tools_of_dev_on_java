package com.example.otp.controller;

import com.example.otp.model.User;
import com.example.otp.model.dto.GenerateOtpRequest;
import com.example.otp.model.dto.ValidateOtpRequest;
import com.example.otp.service.OtpService;
import com.example.otp.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/otp")
public class OtpController {

    private static final Logger log = LoggerFactory.getLogger(OtpController.class);

    private final OtpService otpService;
    private final UserService userService;

    public OtpController(OtpService otpService, UserService userService) {
        this.otpService = otpService;
        this.userService = userService;
    }

    @PostMapping("/generate")
    public ResponseEntity<?> generate(@RequestBody GenerateOtpRequest req, Authentication auth) {
        String login = auth.getName();
        log.info("POST /otp/generate: user='{}', operationId='{}', channel='{}'",
                login, req.getOperationId(), req.getChannel());
        try {
            User user = userService.findByLogin(login);
            otpService.generateAndSend(user.getId(), req.getOperationId(),
                    req.getChannel(), req.getDestination());
            return ResponseEntity.ok(Map.of("message", "OTP code sent successfully"));
        } catch (IllegalArgumentException e) {
            log.warn("OTP generation failed for user '{}': {}", login, e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (RuntimeException e) {
            log.error("OTP delivery error for user '{}': {}", login, e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Failed to deliver OTP: " + e.getMessage()));
        }
    }

    @PostMapping("/validate")
    public ResponseEntity<?> validate(@RequestBody ValidateOtpRequest req, Authentication auth) {
        String login = auth.getName();
        log.info("POST /otp/validate: user='{}', operationId='{}'", login, req.getOperationId());
        boolean valid = otpService.validate(req.getOperationId(), req.getCode());
        if (valid) {
            return ResponseEntity.ok(Map.of("message", "Code is valid"));
        } else {
            log.warn("OTP validation failed: user='{}', operationId='{}'", login, req.getOperationId());
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid or expired code"));
        }
    }
}
