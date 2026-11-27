package com.ejemplo.derosoft.web;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyPasswordVerifierTest {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void acceptsLegacyBcryptHashesAndRejectsWrongPassword() {
        String javaHash = encoder.encode("clave-segura");
        String legacyHash = "$2y$" + javaHash.substring(4);

        assertTrue(LegacyPasswordVerifier.matches("clave-segura", legacyHash, encoder));
        assertFalse(LegacyPasswordVerifier.matches("incorrecta", legacyHash, encoder));
    }

    @Test
    void rejectsMalformedHashes() {
        assertFalse(LegacyPasswordVerifier.matches("clave", "not-a-bcrypt-hash", encoder));
        assertFalse(LegacyPasswordVerifier.matches("clave", null, encoder));
    }

}
