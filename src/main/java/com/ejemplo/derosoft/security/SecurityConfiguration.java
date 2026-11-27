package com.ejemplo.derosoft.security;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

import java.util.Locale;
import java.util.Set;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {
    private static final Set<String> WAREHOUSE_ACTIONS =
            Set.of("materiales", "variantes", "despachos", "terceros");

    @Bean
    PasswordEncoder passwordEncoder() {
        return new LegacyCompatiblePasswordEncoder();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    org.springframework.security.web.authentication.session.SessionAuthenticationStrategy apiSessionAuthenticationStrategy(
            CsrfTokenRepository csrfTokenRepository) {
        return new org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy(
                java.util.List.of(
                        new org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy(),
                        new org.springframework.security.web.csrf.CsrfAuthenticationStrategy(csrfTokenRepository)));
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService users, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    AuthorizationManager<RequestAuthorizationContext> appAuthorizationManager() {
        return (authentication, context) -> {
            String action = context.getRequest().getParameter("action");
            if ("login".equals(action)) {
                return new AuthorizationDecision(true);
            }

            Authentication currentUser = authentication.get();
            if (currentUser == null || !currentUser.isAuthenticated()
                    || "anonymousUser".equals(currentUser.getPrincipal())) {
                return new AuthorizationDecision(false);
            }

            Set<String> roles = currentUser.getAuthorities().stream()
                    .map(authority -> authority.getAuthority().toUpperCase(Locale.ROOT))
                    .collect(java.util.stream.Collectors.toSet());
            if ("usuarios".equals(action)) {
                return new AuthorizationDecision(roles.contains("ROLE_ADMINISTRADOR"));
            }
            if (WAREHOUSE_ACTIONS.contains(action)) {
                return new AuthorizationDecision(roles.contains("ROLE_ADMINISTRADOR")
                        || roles.contains("ROLE_ALMACEN"));
            }
            return new AuthorizationDecision(true);
        };
    }

    @Bean
    SecurityFilterChain applicationSecurity(HttpSecurity http,
                                             AuthorizationManager<RequestAuthorizationContext> appAuthorizationManager,
                                             AuthenticationManager authenticationManager,
                                             SecurityContextRepository securityContextRepository,
                                             CsrfTokenRepository csrfTokenRepository) throws Exception {
        http.authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/", "/css/**", "/js/**", "/error", "/actuator/health").permitAll()
                .requestMatchers("/api/v1/auth/csrf", "/api/v1/auth/login").permitAll()
                .requestMatchers("/app").access(appAuthorizationManager)
                .requestMatchers("/api/v1/users/**").hasRole("ADMINISTRADOR")
                .requestMatchers("/api/v1/materials/**", "/api/v1/clients/**", "/api/v1/providers/**",
                        "/api/v1/satellites/**", "/api/v1/products/**", "/api/v1/variants/**",
                        "/api/v1/orders/**", "/api/v1/dispatches/**", "/api/v1/reports/**")
                        .hasAnyRole("ADMINISTRADOR", "ALMACEN")
                .requestMatchers("/api/v1/**").authenticated()
                .anyRequest().denyAll());
        http.authenticationManager(authenticationManager);
        http.securityContext(context -> context.securityContextRepository(securityContextRepository));
        http.csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository));
        http.formLogin(form -> form
                .loginPage("/app?action=login")
                .loginProcessingUrl("/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .failureUrl("/app?action=login&error=true")
                .successHandler((request, response, authentication) -> {
                    if (authentication.getPrincipal() instanceof PortalUserDetails user) {
                        HttpSession session = request.getSession(true);
                        session.setAttribute("usuario_id", user.getId());
                        session.setAttribute("nombre_usuario", user.getNombre());
                        session.setAttribute("nombre", user.getNombre());
                        session.setAttribute("rol", user.getRol());
                    }
                    response.sendRedirect(request.getContextPath() + "/app?action=dashboard");
                })
                .permitAll());
        http.logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/app?action=login")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID"));
        http.sessionManagement(session -> session.sessionFixation(fixation -> fixation.migrateSession()));
        http.exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, denied) -> {
                    if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                        response.getWriter().write(
                                "{\"error\":\"unauthorized\",\"message\":\"Autenticación requerida.\"}");
                    } else {
                        response.sendRedirect(request.getContextPath() + "/app?action=login");
                    }
                })
                .accessDeniedHandler((request, response, denied) -> {
            if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.getWriter().write("{\"error\":\"forbidden\",\"message\":\"Acceso denegado.\"}");
                return;
            }
            if (denied instanceof MissingCsrfTokenException || denied instanceof InvalidCsrfTokenException) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            HttpSession session = request.getSession(true);
            session.setAttribute("mensaje", "No tienes permiso para acceder a esa sección.");
            session.setAttribute("tipo_mensaje", "danger");
            response.sendRedirect(request.getContextPath() + "/app?action=dashboard");
        }));
        return http.build();
    }
}
