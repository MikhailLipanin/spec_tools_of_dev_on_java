package com.example.otp.service;

import com.example.otp.dao.UserDao;
import com.example.otp.model.User;
import com.example.otp.security.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public UserService(UserDao userDao, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public void register(String login, String rawPassword, String role) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Login cannot be empty");
        }
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("Password cannot be empty");
        }

        String normalizedRole = role == null ? "USER" : role.toUpperCase();
        if (!normalizedRole.equals("ADMIN") && !normalizedRole.equals("USER")) {
            throw new IllegalArgumentException("Role must be ADMIN or USER");
        }

        if (normalizedRole.equals("ADMIN") && userDao.existsAdmin()) {
            throw new IllegalStateException("Administrator account already exists");
        }

        if (userDao.findByLogin(login).isPresent()) {
            throw new IllegalStateException("User with login '" + login + "' already exists");
        }

        User user = new User();
        user.setLogin(login);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(normalizedRole);
        userDao.save(user);
        log.info("Registered new user: login='{}', role='{}'", login, normalizedRole);
    }

    public String login(String login, String rawPassword) {
        User user = userDao.findByLogin(login)
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new IllegalArgumentException("Invalid credentials");
        }

        String token = jwtUtil.generateToken(user.getLogin(), user.getRole());
        log.info("User '{}' logged in successfully", login);
        return token;
    }

    public List<User> getAllNonAdmins() {
        return userDao.findAllNonAdmins();
    }

    public void deleteUser(Long id) {
        User user = userDao.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + id));
        if ("ADMIN".equals(user.getRole())) {
            throw new IllegalArgumentException("Cannot delete admin account");
        }
        userDao.deleteById(id);
        log.info("Deleted user id={}", id);
    }

    public User findByLogin(String login) {
        return userDao.findByLogin(login)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + login));
    }
}
