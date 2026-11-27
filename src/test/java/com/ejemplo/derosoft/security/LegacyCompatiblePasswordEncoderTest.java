package com.ejemplo.derosoft.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyCompatiblePasswordEncoderTest {
    private final LegacyCompatiblePasswordEncoder encoder = new LegacyCompatiblePasswordEncoder();

    @Test
    void acceptsLegacyBcryptHashesAndRejectsWrongPassword() {
        String encodedHash = encoder.encode("clave-segura");
        String legacyHash = "$2y$" + encodedHash.substring(4);

        assertTrue(encoder.matches("clave-segura", legacyHash));
        assertFalse(encoder.matches("incorrecta", legacyHash));
    }

    @Test
    void rejectsMalformedHashes() {
        assertFalse(encoder.matches("clave", "not-a-bcrypt-hash"));
        assertFalse(encoder.matches("clave", null));
    }

}
