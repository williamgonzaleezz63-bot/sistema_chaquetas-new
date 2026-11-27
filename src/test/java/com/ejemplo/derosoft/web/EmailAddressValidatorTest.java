package com.ejemplo.derosoft.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailAddressValidatorTest {
    @Test
    void acceptsNormalEmailAddressesAndRejectsMalformedValues() {
        assertTrue(EmailAddressValidator.isValid("persona@example.com"));
        assertFalse(EmailAddressValidator.isValid("no-es-un-correo"));
        assertFalse(EmailAddressValidator.isValid(""));
    }
}
