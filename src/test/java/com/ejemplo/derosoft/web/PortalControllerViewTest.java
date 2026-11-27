package com.ejemplo.derosoft.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(PortalController.class)
class PortalControllerViewTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JdbcTemplate jdbc;

    @MockitoBean
    private TransactionTemplate transactions;

    @BeforeEach
    void provideEmptyDatabaseResults() {
        when(jdbc.queryForList(anyString())).thenReturn(List.of());
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(0);
    }

    @Test
    void rootRedirectsToCleanLoginRoute() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/app?action=login"));
    }

    @Test
    void protectedPagesRenderFromJavaTemplates() throws Exception {
        for (String action : List.of("dashboard", "crear_op", "remision", "materiales",
                "terceros", "variantes", "despachos", "usuarios")) {
            mockMvc.perform(get("/app")
                            .param("action", action)
                            .sessionAttr("usuario_id", 1)
                            .sessionAttr("rol", "administrador")
                            .sessionAttr("nombre_usuario", "Operador"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void unauthenticatedRequestsRedirectToLoginAction() throws Exception {
        mockMvc.perform(get("/app").param("action", "dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(view().name("redirect:/app?action=login"));
    }

    @Test
    void invalidLoginShowsTheExistingMessage() throws Exception {
        mockMvc.perform(post("/app").param("action", "login")
                        .param("email", "unknown@example.com").param("password", "wrong"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Credenciales incorrectas. Verifique correo y contraseña.")));
    }

    @Test
    void acceptsLegacyBcryptHashesAndCreatesTheSession() throws Exception {
        String javaHash = new BCryptPasswordEncoder().encode("clave-segura");
        String legacyHash = "$2y$" + javaHash.substring(4);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
                "id", 7, "nombre", "Operador", "email", "operador@example.com",
                "password", legacyHash, "rol", "almacen")));

        mockMvc.perform(post("/app").param("action", "login")
                        .param("email", "operador@example.com").param("password", "clave-segura"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/app?action=dashboard"))
                .andExpect(request().sessionAttribute("usuario_id", 7))
                .andExpect(request().sessionAttribute("rol", "almacen"));
    }

    @Test
    void satelliteCannotOpenWarehouseInventory() throws Exception {
        mockMvc.perform(get("/app").param("action", "materiales")
                        .sessionAttr("usuario_id", 2)
                        .sessionAttr("rol", "satelite")
                        .sessionAttr("nombre_usuario", "Taller"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location",
                        "/app?action=dashboard&error=acceso_denegado"));
    }

    @Test
    void flashMessagesRenderWithBootstrapAlertStyles() throws Exception {
        mockMvc.perform(get("/app").param("action", "dashboard")
                        .sessionAttr("usuario_id", 3)
                        .sessionAttr("rol", "administrador")
                        .sessionAttr("nombre_usuario", "Operador")
                        .sessionAttr("mensaje", "Material guardado.")
                        .sessionAttr("tipo_mensaje", "success"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("alert-success")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Material guardado.")));
    }
}
