package com.athleteos.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;

@Service
public class PasswordService {

    private final PasswordEncoder passwordEncoder;

    public PasswordService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    public String hashPassword(String password) {
        if (password == null ||
            password.length() < 12 ||
            password.length() > 64 ||
            password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException(
                "Invalid password length");
        }

        return passwordEncoder.encode(password);
    }

    public boolean verifyPassword(
            String rawPassword, String passwordHash) {

        return passwordEncoder.matches(
            rawPassword, passwordHash);
    }
}
