package com.ejemplo.derosoft.web;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {
    private PasswordPolicy() {
    }

    public static String validationError(String password) {
        int length = password.codePointCount(0, password.length());
        if (length < 12) {
            return "La contraseña debe tener al menos 12 caracteres.";
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return "La contraseña no puede superar 72 bytes UTF-8.";
        }
        boolean lowercase = false;
        boolean uppercase = false;
        boolean digit = false;
        boolean symbol = false;
        for (int offset = 0; offset < password.length();) {
            int character = password.codePointAt(offset);
            lowercase |= Character.isLowerCase(character);
            uppercase |= Character.isUpperCase(character);
            digit |= Character.isDigit(character);
            int category = Character.getType(character);
            symbol |= switch (category) {
                case Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION,
                        Character.START_PUNCTUATION, Character.END_PUNCTUATION,
                        Character.OTHER_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION,
                        Character.FINAL_QUOTE_PUNCTUATION, Character.MATH_SYMBOL,
                        Character.CURRENCY_SYMBOL, Character.MODIFIER_SYMBOL,
                        Character.OTHER_SYMBOL -> true;
                default -> false;
            };
            offset += Character.charCount(character);
        }
        if (!lowercase || !uppercase || !digit || !symbol) {
            return "Incluye al menos una minúscula, una mayúscula, un número y un símbolo.";
        }
        return null;
    }
}
