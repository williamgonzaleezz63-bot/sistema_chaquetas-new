package com.ejemplo.derosoft.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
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
import java.util.Map;
import java.util.Set;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {
    private static final Set<String> WAREHOUSE_READ_ACTIONS =
            Set.of("dashboard", "materiales", "variantes", "terceros");
    private static final Set<String> MATERIAL_WRITE_ACTIONS =
            Set.of("guardar_material", "editar_material");
    private static final Set<String> VARIANT_WRITE_ACTIONS =
            Set.of("crear_modelo", "editar_modelo", "crear_variante_bom", "editar_variante_bom");
    private static final Set<String> WAREHOUSE_DELETE_ACTIONS =
            Set.of("eliminar_material", "eliminar_modelo", "eliminar_variante");
    private static final Set<String> THIRD_PARTY_WRITE_ACTIONS =
            Set.of("crear_cliente", "editar_cliente", "crear_proveedor", "editar_proveedor");
    private static final Set<String> SATELLITE_READ_ACTIONS = Set.of("dashboard", "remision");
    private static final String[] WAREHOUSE_API_RESOURCES = {
            "/api/v1/materials", "/api/v1/materials/**",
            "/api/v1/clients", "/api/v1/clients/**",
            "/api/v1/providers", "/api/v1/providers/**",
            "/api/v1/satellites", "/api/v1/satellites/**",
            "/api/v1/products", "/api/v1/products/**",
            "/api/v1/variants", "/api/v1/variants/**"
    };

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
            HttpServletRequest request = context.getRequest();
            String[] requestedActions = request.getParameterValues("action");
            if (requestedActions != null && requestedActions.length != 1) {
                return new AuthorizationDecision(false);
            }
            String action = requestedActions == null || requestedActions[0].isBlank()
                    ? "dashboard" : requestedActions[0].trim().toLowerCase(Locale.ROOT);
            String method = request.getMethod();
            boolean readOnly = "GET".equals(method) || "HEAD".equals(method);
            if ("login".equals(action)) {
                return new AuthorizationDecision(readOnly);
            }
            if (!readOnly && !"POST".equals(method)) {
                return new AuthorizationDecision(false);
            }

            Authentication currentUser = authentication.get();
            if (currentUser == null || !currentUser.isAuthenticated()
                    || "anonymousUser".equals(currentUser.getPrincipal())) {
                return new AuthorizationDecision(false);
            }

            Set<String> roles = currentUser.getAuthorities().stream()
                    .map(authority -> authority.getAuthority().toUpperCase(Locale.ROOT))
                    .collect(java.util.stream.Collectors.toSet());
            if (roles.contains("ROLE_ADMINISTRADOR")) {
                return new AuthorizationDecision(true);
            }
            if (roles.contains("ROLE_ALMACEN")) {
                if (readOnly) {
                    return new AuthorizationDecision(WAREHOUSE_READ_ACTIONS.contains(action));
                }
                return new AuthorizationDecision(isWarehouseWriteAllowed(request, action));
            }
            return new AuthorizationDecision(readOnly && roles.contains("ROLE_SATELITE")
                    && SATELLITE_READ_ACTIONS.contains(action));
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
                .requestMatchers("/api/v1/auth/**").authenticated()
                .requestMatchers("/app").access(appAuthorizationManager)
                .requestMatchers("/api/v1/users/**").hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.GET, WAREHOUSE_API_RESOURCES)
                        .hasAnyRole("ADMINISTRADOR", "ALMACEN")
                .requestMatchers(HttpMethod.HEAD, WAREHOUSE_API_RESOURCES)
                        .hasAnyRole("ADMINISTRADOR", "ALMACEN")
                .requestMatchers(HttpMethod.POST, WAREHOUSE_API_RESOURCES)
                        .hasAnyRole("ADMINISTRADOR", "ALMACEN")
                .requestMatchers(HttpMethod.PUT, WAREHOUSE_API_RESOURCES)
                        .hasAnyRole("ADMINISTRADOR", "ALMACEN")
                .requestMatchers(HttpMethod.DELETE, WAREHOUSE_API_RESOURCES)
                        .hasRole("ADMINISTRADOR")
                .requestMatchers("/api/v1/**").hasRole("ADMINISTRADOR")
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

    private static boolean isWarehouseWriteAllowed(HttpServletRequest request, String action) {
        return switch (action) {
            case "materiales" -> hasExactlyOneAction(request, MATERIAL_WRITE_ACTIONS,
                    WAREHOUSE_DELETE_ACTIONS);
            case "variantes" -> hasExactlyOneAction(request, VARIANT_WRITE_ACTIONS,
                    WAREHOUSE_DELETE_ACTIONS);
            case "terceros" -> hasSingleParameterValue(request, "accion", THIRD_PARTY_WRITE_ACTIONS);
            default -> false;
        };
    }

    private static boolean hasExactlyOneAction(HttpServletRequest request, Set<String> allowed,
                                               Set<String> forbidden) {
        Map<String, String[]> parameters = request.getParameterMap();
        if (forbidden.stream().anyMatch(parameters::containsKey)) {
            return false;
        }
        Set<String> submitted = allowed.stream().filter(parameters::containsKey)
                .collect(java.util.stream.Collectors.toSet());
        if (submitted.size() != 1) {
            return false;
        }
        String[] values = parameters.get(submitted.iterator().next());
        return values != null && values.length == 1 && values[0] != null && !values[0].isBlank();
    }

    private static boolean hasSingleParameterValue(HttpServletRequest request, String name,
                                                   Set<String> allowedValues) {
        String[] values = request.getParameterValues(name);
        return values != null && values.length == 1 && allowedValues.contains(values[0]);
    }
}
