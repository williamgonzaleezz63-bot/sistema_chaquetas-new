package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.entity.Usuario;
import com.ejemplo.derosoft.persistence.repository.UsuarioRepository;
import com.ejemplo.derosoft.web.EmailAddressValidator;
import com.ejemplo.derosoft.web.PasswordPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@Transactional
public class UserManagementService {
    private static final Set<String> ROLES = Set.of("administrador", "almacen", "satelite");

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;

    public UserManagementService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
    }

    public Usuario create(String name, String email, String role, String rawPassword) {
        validateIdentity(name, email, role);
        validatePassword(rawPassword);
        return usuarios.save(new Usuario(name.trim(), email.trim(), passwordEncoder.encode(rawPassword), role));
    }

    public Usuario update(int id, String name, String email, String role, String rawPassword) {
        if (id <= 0) {
            throw new IllegalArgumentException("Selecciona un usuario válido.");
        }
        validateIdentity(name, email, role);
        if (rawPassword != null && !rawPassword.isBlank()) {
            validatePassword(rawPassword);
        }
        Usuario usuario = usuarios.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El usuario no existe."));
        usuario.setNombre(name.trim());
        usuario.setEmail(email.trim());
        usuario.setRol(role);
        if (rawPassword != null && !rawPassword.isBlank()) {
            usuario.setPassword(passwordEncoder.encode(rawPassword));
        }
        return usuarios.save(usuario);
    }

    public void delete(int id, int currentUserId) {
        if (id <= 0 || id == currentUserId) {
            throw new IllegalArgumentException("No puedes eliminar el usuario de la sesión actual.");
        }
        if (!usuarios.existsById(id)) {
            throw new IllegalArgumentException("El usuario no existe.");
        }
        usuarios.deleteById(id);
    }

    private void validateIdentity(String name, String email, String role) {
        if (name == null || name.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("Completa todos los campos obligatorios.");
        }
        if (!EmailAddressValidator.isValid(email.trim())) {
            throw new IllegalArgumentException("Escribe un correo electrónico válido.");
        }
        if (!ROLES.contains(role)) {
            throw new IllegalArgumentException("Selecciona un rol válido.");
        }
    }

    private void validatePassword(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("La contraseña es obligatoria.");
        }
        String error = PasswordPolicy.validationError(password);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
    }
}
