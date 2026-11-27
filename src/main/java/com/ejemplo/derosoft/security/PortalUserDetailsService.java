package com.ejemplo.derosoft.security;

import com.ejemplo.derosoft.persistence.repository.UsuarioRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PortalUserDetailsService implements UserDetailsService {
    private final UsuarioRepository usuarios;

    public PortalUserDetailsService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return usuarios.findByEmail(email)
                .map(PortalUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales incorrectas."));
    }
}
