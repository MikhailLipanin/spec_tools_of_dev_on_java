package com.example.otp.controller;

import com.example.otp.model.dto.LoginRequest;
import com.example.otp.model.dto.RegisterRequest;
import com.example.otp.model.dto.TokenResponse;
import com.example.otp.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest req) {
        log.info("POST /auth/register: login='{}', role='{}'", req.getLogin(), req.getRole());
        try {
            userService.register(req.getLogin(), req.getPassword(), req.getRole());
            return ResponseEntity.ok(Map.of("message", "User registered successfully"));
        } catch (IllegalStateException e) {
            log.warn("Registration rejected: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            log.warn("Registration invalid input: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        log.info("POST /auth/login: login='{}'", req.getLogin());
        try {
            String token = userService.login(req.getLogin(), req.getPassword());
            return ResponseEntity.ok(new TokenResponse(token));
        } catch (IllegalArgumentException e) {
            log.warn("Login failed for '{}': {}", req.getLogin(), e.getMessage());
            return ResponseEntity.status(401).body(Map.of("error", e.getMessage()));
        }
    }
}
