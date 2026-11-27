package com.ejemplo.derosoft;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.reset-admin", havingValue = "true")
public class AdminPasswordResetRunner implements CommandLineRunner {
    private static final String ADMIN_EMAIL = "admin@fabrica.com";

    private final JdbcTemplate jdbc;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AdminPasswordResetRunner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        String password = System.getenv("ADMIN_RESET_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("Define ADMIN_RESET_PASSWORD para restablecer la cuenta.");
        }

        String hash = passwordEncoder.encode(password);
        int updated = jdbc.update("UPDATE usuarios SET password = ?, rol = 'administrador' WHERE email = ?",
                hash, ADMIN_EMAIL);
        if (updated == 0) {
            jdbc.update("""
                    INSERT INTO usuarios (nombre, email, password, rol)
                    VALUES ('Administrador del Sistema', ?, ?, 'administrador')
                    """, ADMIN_EMAIL, hash);
        }
        System.out.println("La contraseña del administrador fue restablecida.");
    }
}
