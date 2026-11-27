package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.entity.Usuario;
import com.ejemplo.derosoft.persistence.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserManagementServiceTest {
    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserManagementService service;

    @Test
    void weakPasswordIsRejectedBeforePersistence() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create("Operador", "operador@example.com", "almacen", "123"));

        verify(usuarios, never()).save(any(Usuario.class));
        verify(passwordEncoder, never()).encode(any(CharSequence.class));
    }

    @Test
    void newUsersArePersistedWithAnEncodedPassword() {
        when(passwordEncoder.encode("StrongPassword123!")).thenReturn("bcrypt-hash");
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Usuario saved = service.create(" Operador ", " operador@example.com ",
                "almacen", "StrongPassword123!");

        assertEquals("Operador", saved.getNombre());
        assertEquals("operador@example.com", saved.getEmail());
        assertEquals("bcrypt-hash", saved.getPassword());
        assertEquals("almacen", saved.getRol());
    }
}
