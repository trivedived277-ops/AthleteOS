package com.athleteos.service;

import com.athleteos.config.PasswordConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordServiceTest {

    private PasswordService passwordService;

    @BeforeEach
    void setUp() {
        passwordService = new PasswordService(new PasswordConfig().passwordEncoder());
    }

    @Test
    void hashesAndVerifiesValidPasswordWithBcrypt() {
        String raw = "StrongAthletePass!2026";
        String hash = passwordService.hashPassword(raw);

        assertNotNull(hash);
        assertNotEquals(raw, hash);
        assertTrue(hash.startsWith("{bcrypt}"));
        assertTrue(passwordService.verifyPassword(raw, hash));
        assertFalse(passwordService.verifyPassword("WrongPassword!2026", hash));
    }

    @Test
    void rejectsPasswordsOutsideAllowedLengthBounds() {
        assertThrows(IllegalArgumentException.class, () -> passwordService.hashPassword(null));
        assertThrows(IllegalArgumentException.class, () -> passwordService.hashPassword("Short1!"));
        assertThrows(IllegalArgumentException.class, () -> passwordService.hashPassword("a".repeat(65)));
    }

    @Test
    void rejectsMultiBytePasswordsExceedingBcryptByteLimit() {
        String multibyte = "é".repeat(40); // 40 chars, 80 UTF-8 bytes > 72
        assertThrows(IllegalArgumentException.class, () -> passwordService.hashPassword(multibyte));
    }
}
