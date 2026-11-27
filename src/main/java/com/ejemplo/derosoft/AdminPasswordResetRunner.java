package com.ejemplo.derosoft;

import com.ejemplo.derosoft.web.PasswordPolicy;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import com.ejemplo.derosoft.persistence.entity.Usuario;
import com.ejemplo.derosoft.persistence.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.reset-admin", havingValue = "true")
public class AdminPasswordResetRunner implements CommandLineRunner {
    private static final String ADMIN_EMAIL = "admin@fabrica.com";

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;

    public AdminPasswordResetRunner(UsuarioRepository usuarios, PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        String password = System.getenv("ADMIN_RESET_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("Define ADMIN_RESET_PASSWORD para restablecer la cuenta.");
        }
        String passwordError = PasswordPolicy.validationError(password);
        if (passwordError != null) {
            throw new IllegalStateException(passwordError);
        }

        Usuario admin = usuarios.findByEmail(ADMIN_EMAIL)
                .orElseGet(() -> new Usuario("Administrador del Sistema", ADMIN_EMAIL, "", "administrador"));
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRol("administrador");
        usuarios.save(admin);
        System.out.println("La contraseña del administrador fue restablecida.");
    }
}
