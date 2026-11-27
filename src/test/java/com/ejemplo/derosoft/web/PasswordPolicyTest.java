package com.ejemplo.derosoft.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordPolicyTest {
    @Test
    void acceptsLongPasswordWithAllRequiredCharacterTypes() {
        assertNull(PasswordPolicy.validationError("UnaClaveFuerte!2026"));
    }

    @Test
    void rejectsShortPasswordsAndPasswordsMissingACharacterType() {
        assertTrue(PasswordPolicy.validationError("Aa1!corta").contains("12 caracteres"));
        assertTrue(PasswordPolicy.validationError("abcdefghijkl").contains("minúscula"));
    }

    @Test
    void rejectsPasswordsThatExceedBcryptUtf8Limit() {
        assertTrue(PasswordPolicy.validationError("á".repeat(37) + "Aa1!")
                .contains("72 bytes UTF-8"));
    }
}
