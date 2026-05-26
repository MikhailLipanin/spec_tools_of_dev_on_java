package com.example.otp.controller;

import com.example.otp.model.OtpConfig;
import com.example.otp.model.User;
import com.example.otp.model.dto.UpdateConfigRequest;
import com.example.otp.service.OtpConfigService;
import com.example.otp.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private static final Logger log = LoggerFactory.getLogger(AdminController.class);

    private final UserService userService;
    private final OtpConfigService otpConfigService;

    public AdminController(UserService userService, OtpConfigService otpConfigService) {
        this.userService = userService;
        this.otpConfigService = otpConfigService;
    }

    @GetMapping("/users")
    public ResponseEntity<List<User>> listUsers() {
        log.info("GET /admin/users");
        List<User> users = userService.getAllNonAdmins();
        users.forEach(u -> u.setPassword(null));
        return ResponseEntity.ok(users);
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        log.info("DELETE /admin/users/{}", id);
        try {
            userService.deleteUser(id);
            return ResponseEntity.ok(Map.of("message", "User deleted successfully"));
        } catch (IllegalArgumentException e) {
            log.warn("Delete user failed: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/config")
    public ResponseEntity<?> updateConfig(@RequestBody UpdateConfigRequest req) {
        log.info("PUT /admin/config: codeLength={}, ttlSeconds={}", req.getCodeLength(), req.getTtlSeconds());
        try {
            otpConfigService.updateConfig(req.getCodeLength(), req.getTtlSeconds());
            OtpConfig updated = otpConfigService.getConfig();
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            log.warn("Config update failed: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/config")
    public ResponseEntity<OtpConfig> getConfig() {
        log.info("GET /admin/config");
        return ResponseEntity.ok(otpConfigService.getConfig());
    }
}
