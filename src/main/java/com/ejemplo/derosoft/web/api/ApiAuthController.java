package com.ejemplo.derosoft.web.api;

import com.ejemplo.derosoft.security.PortalUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class ApiAuthController {
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();
    private final SecurityContextHolderStrategy contextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();

    public ApiAuthController(AuthenticationManager authenticationManager,
                             SecurityContextRepository securityContextRepository,
                             SessionAuthenticationStrategy sessionAuthenticationStrategy) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken csrfToken) {
        return Map.of("token", csrfToken.getToken(),
                "headerName", csrfToken.getHeaderName(),
                "parameterName", csrfToken.getParameterName());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest credentials,
                                   HttpServletRequest request, HttpServletResponse response) {
        if (credentials == null || credentials.email() == null || credentials.email().isBlank()
                || credentials.password() == null || credentials.password().isBlank()) {
            return ResponseEntity.badRequest().body(error("invalid_request", "Correo y contraseña son obligatorios."));
        }

        try {
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            credentials.email().trim(), credentials.password()));
            sessionAuthenticationStrategy.onAuthentication(authentication, request, response);
            SecurityContext context = contextHolderStrategy.createEmptyContext();
            context.setAuthentication(authentication);
            contextHolderStrategy.setContext(context);
            securityContextRepository.saveContext(context, request, response);
            PortalUserDetails user = (PortalUserDetails) authentication.getPrincipal();
            return ResponseEntity.ok(new AuthenticatedUser(user.getId(), user.getNombre(),
                    user.getUsername(), user.getRol()));
        } catch (AuthenticationException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(error("invalid_credentials", "Correo o contraseña incorrectos."));
        }
    }

    @GetMapping("/session")
    public ResponseEntity<?> session(@AuthenticationPrincipal PortalUserDetails user) {
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(error("unauthorized", "Autenticación requerida."));
        }
        return ResponseEntity.ok(new AuthenticatedUser(user.getId(), user.getNombre(),
                user.getUsername(), user.getRol()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        logoutHandler.logout(request, response, contextHolderStrategy.getContext().getAuthentication());
        return ResponseEntity.noContent().build();
    }

    private static Map<String, String> error(String code, String message) {
        return Map.of("error", code, "message", message);
    }

    public record LoginRequest(String email, String password) {
    }

    public record AuthenticatedUser(Integer id, String name, String email, String role) {
    }
}
