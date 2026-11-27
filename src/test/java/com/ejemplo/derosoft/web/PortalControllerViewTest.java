package com.ejemplo.derosoft.web;

import com.ejemplo.derosoft.persistence.entity.Usuario;
import com.ejemplo.derosoft.security.PortalUserDetails;
import com.ejemplo.derosoft.security.SecurityConfiguration;
import com.ejemplo.derosoft.service.BusinessDirectoryService;
import com.ejemplo.derosoft.service.InventoryService;
import com.ejemplo.derosoft.service.OrderPlanningService;
import com.ejemplo.derosoft.service.PortalViewService;
import com.ejemplo.derosoft.service.ProductCatalogService;
import com.ejemplo.derosoft.service.ProductionService;
import com.ejemplo.derosoft.service.UserManagementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PortalController.class)
@Import(SecurityConfiguration.class)
class PortalControllerViewTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean private PortalViewService views;
    @MockitoBean private InventoryService inventory;
    @MockitoBean private OrderPlanningService orderPlanning;
    @MockitoBean private BusinessDirectoryService directory;
    @MockitoBean private ProductCatalogService productCatalog;
    @MockitoBean private ProductionService production;
    @MockitoBean private UserManagementService userManagement;
    @MockitoBean private UserDetailsService userDetailsService;

    @BeforeEach
    void provideEmptyDatabaseResults() {
        when(views.dashboardOrders()).thenReturn(List.of());
        when(views.orderVariants()).thenReturn(List.of());
        when(views.recipeForCalculation(any(Integer.class))).thenReturn(List.of());
        when(views.materialsWithProviders()).thenReturn(List.of());
        when(views.providersByName()).thenReturn(List.of());
        when(views.inventoryMovements()).thenReturn(List.of());
        when(views.clientsById()).thenReturn(List.of());
        when(views.providersById()).thenReturn(List.of());
        when(views.productsByName()).thenReturn(List.of());
        when(views.materialsByName()).thenReturn(List.of());
        when(views.variantsWithStock()).thenReturn(List.of());
        when(views.allRecipes()).thenReturn(List.of());
        when(views.recipesForEdit(any(Integer.class))).thenReturn(List.of());
        when(views.ordersForRemission()).thenReturn(List.of());
        when(views.satellitesByName()).thenReturn(List.of());
        when(views.remissionMaterials(any(Integer.class))).thenReturn(List.of());
        when(views.clientsByCompany()).thenReturn(List.of());
        when(views.variantsForDispatch()).thenReturn(List.of());
        when(views.dispatchDetails()).thenReturn(List.of());
        when(views.usersById()).thenReturn(List.of());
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
                            .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                            .sessionAttr("usuario_id", 1)
                            .sessionAttr("rol", "administrador")
                            .sessionAttr("nombre_usuario", "Operador"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void protectedPageIncludesCsrfInputForPostForms() throws Exception {
        mockMvc.perform(get("/app").param("action", "usuarios")
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .sessionAttr("usuario_id", 1)
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")));
    }

    @Test
    void postWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/app")
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "usuarios")
                        .param("accion", "eliminar")
                        .param("id", "2"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userManagement);
    }

    @Test
    void unauthenticatedRequestsRedirectToLoginAction() throws Exception {
        mockMvc.perform(get("/app").param("action", "dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/app?action=login"));
    }

    @Test
    void invalidLoginShowsTheExistingMessage() throws Exception {
        when(userDetailsService.loadUserByUsername("unknown@example.com"))
                .thenThrow(new UsernameNotFoundException("not found"));

        mockMvc.perform(post("/login").with(csrf())
                        .param("email", "unknown@example.com").param("password", "wrong"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/app?action=login&error=true"));
    }

    @Test
    void passwordRecoveryRoutesAndLoginLinkAreRemoved() throws Exception {
        mockMvc.perform(get("/app").param("action", "login"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("¿Olvidaste tu contraseña?"))));

        for (String action : List.of("forgot_password", "reset_password")) {
            mockMvc.perform(get("/app").param("action", action))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(header().string("Location", "/app?action=login"));
        }
    }

    @Test
    void userPasswordFormUsesCustomValidationWithoutNativePasswordLimits() throws Exception {
        mockMvc.perform(get("/app").param("action", "usuarios")
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .sessionAttr("usuario_id", 1)
                        .sessionAttr("rol", "administrador")
                        .sessionAttr("nombre_usuario", "Operador"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("novalidate data-validate-form")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-password-validation")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("maxlength=\"72\""))));
    }

    @Test
    void showsPasswordPolicyErrorsFromTheUserService() throws Exception {
        doThrow(new IllegalArgumentException("La contraseña debe tener al menos 12 caracteres."))
                .when(userManagement).create("Usuario de prueba", "prueba@example.com", "almacen", "123");

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "usuarios")
                        .param("accion", "crear")
                        .param("nombre", "Usuario de prueba")
                        .param("email", "prueba@example.com")
                        .param("rol", "almacen")
                        .param("password", "123")
                        .sessionAttr("usuario_id", 1)
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("12 caracteres")));

        verify(userManagement).create("Usuario de prueba", "prueba@example.com", "almacen", "123");
    }

    @Test
    void deletingAUserDoesNotRequireTheRoleFormField() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "usuarios")
                        .param("accion", "eliminar")
                        .param("id", "2")
                        .sessionAttr("usuario_id", 1)
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("Usuario eliminado")));

        verify(userManagement).delete(2, 1);
    }

    @Test
    void acceptsLegacyBcryptHashesAndCreatesTheSession() throws Exception {
        String encodedHash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
                .encode("clave-segura");
        String legacyHash = "$2y$" + encodedHash.substring(4);
        Usuario usuario = new Usuario("Operador", "operador@example.com", legacyHash, "almacen");
        usuario.setId(7);
        when(userDetailsService.loadUserByUsername("operador@example.com"))
                .thenReturn(new PortalUserDetails(usuario));

        mockMvc.perform(post("/login").with(csrf())
                        .param("email", "operador@example.com").param("password", "clave-segura"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/app?action=dashboard"))
                .andExpect(request().sessionAttribute("usuario_id", 7))
                .andExpect(request().sessionAttribute("rol", "almacen"));
    }

    @Test
    void satelliteCannotOpenWarehouseInventory() throws Exception {
        mockMvc.perform(get("/app").param("action", "materiales")
                        .with(user("taller").roles("SATELITE")))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/app?action=dashboard"))
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("No tienes permiso")));
    }

    @Test
    void flashMessagesRenderWithBootstrapAlertStyles() throws Exception {
        mockMvc.perform(get("/app").param("action", "dashboard")
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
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
