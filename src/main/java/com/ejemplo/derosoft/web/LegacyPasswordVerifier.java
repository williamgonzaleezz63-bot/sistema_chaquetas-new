package com.ejemplo.derosoft.web;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

final class LegacyPasswordVerifier {
    private LegacyPasswordVerifier() {
    }

    static boolean matches(String rawPassword, String storedHash, BCryptPasswordEncoder encoder) {
        if (storedHash == null || !storedHash.matches("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$")) {
            return false;
        }
        String compatibleHash = storedHash.startsWith("$2y$")
                ? "$2a$" + storedHash.substring(4) : storedHash;
        return encoder.matches(rawPassword, compatibleHash);
    }
}
