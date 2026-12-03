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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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
    void warehouseCanAccessOnlyItsCatalogModules() throws Exception {
        for (String action : List.of("materiales", "variantes", "terceros")) {
            mockMvc.perform(get("/app").param("action", action)
                            .with(user("almacen").roles("ALMACEN"))
                            .sessionAttr("rol", "almacen"))
                    .andExpect(status().isOk());
        }

        for (String action : List.of("usuarios", "despachos", "crear_op", "remision")) {
            mockMvc.perform(get("/app").param("action", action)
                            .with(user("almacen").roles("ALMACEN")))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(header().string("Location", "/app?action=dashboard"));
        }
    }

    @Test
    void warehouseDashboardIsReadOnly() throws Exception {
        when(views.dashboardOrders()).thenReturn(List.of(Map.ofEntries(
                Map.entry("id", 1), Map.entry("codigo_op", "OP-1"),
                Map.entry("nombre_modelo", "Chaqueta"), Map.entry("sku", "CH-1"),
                Map.entry("genero", "Unisex"), Map.entry("color", "Negro"), Map.entry("talla", "M"),
                Map.entry("cantidad_a_fabricar", 2), Map.entry("taller", "Sin Asignar"),
                Map.entry("fecha_creacion", "2026-12-02"), Map.entry("fecha_limite", "2026-12-10"),
                Map.entry("vencida", 0), Map.entry("estado", "Pendiente"))));

        mockMvc.perform(get("/app").param("action", "dashboard")
                        .with(user("almacen").roles("ALMACEN"))
                        .sessionAttr("rol", "almacen"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Pendiente")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("name=\"cambiar_estado\""))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Crear orden de producción"))));
    }

    @Test
    void warehouseCannotDeleteThroughWebForms() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("almacen").roles("ALMACEN"))
                        .param("action", "materiales")
                        .param("eliminar_material", "1")
                        .param("id", "7"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("almacen").roles("ALMACEN"))
                        .param("action", "variantes")
                        .param("eliminar_variante", "1")
                        .param("id", "7"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("almacen").roles("ALMACEN"))
                        .param("action", "terceros")
                        .param("accion", "eliminar_cliente")
                        .param("id", "7"))
                .andExpect(status().is3xxRedirection());

        verifyNoInteractions(inventory, productCatalog, directory);
    }

    @Test
    void warehouseCanUpdateMaterialThroughAllowedPost() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("almacen").roles("ALMACEN"))
                        .sessionAttr("usuario_id", 1)
                        .param("action", "materiales")
                        .param("editar_material", "1")
                        .param("id", "7")
                        .param("codigo", "MAT-7")
                        .param("nombre", "Tela")
                        .param("unidad_medida", "metros")
                        .param("stock_disponible", "10")
                        .param("stock_minimo", "1")
                        .param("proveedor_id", "2")
                        .param("observacion_ajuste", "Ajuste manual"))
                .andExpect(status().is3xxRedirection());

        verify(inventory).updateMaterial(7, "MAT-7", "Tela", "metros",
                new BigDecimal("10"), new BigDecimal("1"), 2, 1, "Ajuste manual");
    }

    @Test
    void nonAdministratorsCannotChangeOrderStateOrAssignSatellite() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("almacen").roles("ALMACEN"))
                        .param("action", "dashboard")
                        .param("cambiar_estado", "1")
                        .param("op_id", "7")
                        .param("nuevo_estado", "Finalizada"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("satellite").roles("SATELITE"))
                        .param("action", "remision")
                        .param("asignar_satelite", "1")
                        .param("op_id", "7")
                        .param("satelite_id", "2"))
                .andExpect(status().is3xxRedirection());

        verifyNoInteractions(production);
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

    @Test
    void variantFormStartsWithOneBomRowAndProvidesDynamicControls() throws Exception {
        when(views.productsByName()).thenReturn(List.of(Map.of(
                "id", 1, "nombre_modelo", "Modelo de prueba", "descripcion", "Descripción")));
        String html = mockMvc.perform(get("/app").param("action", "variantes")
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .sessionAttr("usuario_id", 1)
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-bom-add")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-bom-remove")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/js/bom-editor.js")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Modelos registrados")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"crear_modelo\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"eliminar_modelo\"")))
                .andReturn().getResponse().getContentAsString();

        assertEquals(2L, Pattern.compile("class=\"bom-row\"").matcher(html).results().count(),
                "El formulario debe renderizar una fila editable y otra dentro del template dinámico.");
    }

    @Test
    void creatingMaterialPostsToTheInventoryService() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "materiales")
                        .param("guardar_material", "1")
                        .param("codigo", "TEL-001")
                        .param("nombre", "Tela impermeable")
                        .param("unidad_medida", "metros")
                        .param("stock_disponible", "10.5")
                        .param("stock_minimo", "2")
                        .param("proveedor_id", "")
                        .sessionAttr("usuario_id", 7)
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("Material registrado")));

        verify(inventory).createMaterial("TEL-001", "Tela impermeable", "metros",
                new BigDecimal("10.5"), new BigDecimal("2"), null, 7);
    }

    @Test
    void invalidMaterialQuantitiesAreReportedInsteadOfSilentlyBecomingZero() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "materiales")
                        .param("guardar_material", "1")
                        .param("codigo", "TEL-001")
                        .param("nombre", "Tela impermeable")
                        .param("unidad_medida", "metros")
                        .param("stock_disponible", "diez")
                        .param("stock_minimo", "2")
                        .sessionAttr("usuario_id", 7)
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("cantidad numérica válida")));

        verifyNoInteractions(inventory);
    }

    @Test
    void creatingVariantSavesEachSelectedMaterialAndIgnoresBlankRows() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "variantes")
                        .param("crear_variante_bom", "1")
                        .param("producto_id", "3")
                        .param("sku", "CHQ-001")
                        .param("genero", "Hombre")
                        .param("color", "Negro")
                        .param("talla", "M")
                        .param("material_id", "4", "5", "")
                        .param("cantidad_requerida", "1.5", "2", "")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("BOM creadas")));

        verify(productCatalog).saveVariant(null, 3, "CHQ-001", "Hombre", "Negro", "M",
                List.of(new ProductCatalogService.RecipeLine(4, new BigDecimal("1.5")),
                        new ProductCatalogService.RecipeLine(5, new BigDecimal("2"))));
    }

    @Test
    void editingMaterialPostsTheSelectedIdAndAllUpdatedFields() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "materiales")
                        .param("editar_material", "1")
                        .param("id", "8")
                        .param("codigo", "TEL-008")
                        .param("nombre", "Tela revisada")
                        .param("unidad_medida", "metros")
                        .param("stock_disponible", "12.5")
                        .param("stock_minimo", "2")
                        .param("proveedor_id", "")
                        .param("observacion_ajuste", "Actualización")
                        .sessionAttr("usuario_id", 7)
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("Material actualizado")));

        verify(inventory).updateMaterial(8, "TEL-008", "Tela revisada", "metros",
                new BigDecimal("12.5"), new BigDecimal("2"), null, 7, "Actualización");
    }

    @Test
    void editingVariantPostsItsExistingBomLines() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "variantes")
                        .param("editar_variante_bom", "1")
                        .param("id", "9")
                        .param("producto_id", "3")
                        .param("sku", "CHQ-009")
                        .param("genero", "Mujer")
                        .param("color", "Azul")
                        .param("talla", "S")
                        .param("material_id_edit", "6")
                        .param("cantidad_requerida_edit", "1.25")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("receta actualizadas")));

        verify(productCatalog).saveVariant(9, 3, "CHQ-009", "Mujer", "Azul", "S",
                List.of(new ProductCatalogService.RecipeLine(6, new BigDecimal("1.25"))));
    }

    @Test
    void dashboardStateChangePostsTheSelectedOrderAndState() throws Exception {
        when(production.changeOrderState(12, "En Produccion")).thenReturn(true);

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "dashboard")
                        .param("cambiar_estado", "1")
                        .param("op_id", "12")
                        .param("nuevo_estado", "En Produccion")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/app?action=dashboard"));

        verify(production).changeOrderState(12, "En Produccion");
    }

    @Test
    void pendingOrderShowsStateAwareCancellationConfirmation() throws Exception {
        when(views.dashboardOrders()).thenReturn(List.of(Map.ofEntries(
                Map.entry("id", 12), Map.entry("codigo_op", "OP-12"),
                Map.entry("cantidad_a_fabricar", 2), Map.entry("estado", "Pendiente"),
                Map.entry("nombre_modelo", "Chaqueta"), Map.entry("sku", "CH-12"),
                Map.entry("genero", "Unisex"), Map.entry("color", "Negro"),
                Map.entry("talla", "M"), Map.entry("taller", "Sin asignar"),
                Map.entry("fecha_creacion", "2026-12-01"), Map.entry("fecha_limite", ""),
                Map.entry("vencida", 0))));

        mockMvc.perform(get("/app").param("action", "dashboard")
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"cancelar_op\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "La orden OP-12 se encuentra en estado Pendiente.")));
    }

    @Test
    void administratorCanCancelOrderAndWarehouseCannot() throws Exception {
        when(production.cancelOrder(12, 7)).thenReturn(true);
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "dashboard").param("cancelar_op", "1").param("op_id", "12")
                        .sessionAttr("usuario_id", 7).sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("materiales regresaron al inventario")));
        verify(production).cancelOrder(12, 7);

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("almacen").roles("ALMACEN"))
                        .param("action", "dashboard").param("cancelar_op", "1").param("op_id", "12")
                        .sessionAttr("usuario_id", 7).sessionAttr("rol", "almacen"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("No tienes permiso")));
    }

    @Test
    void creatingModelCallsTheProductCatalogService() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "variantes")
                        .param("crear_modelo", "1")
                        .param("nombre_modelo", "Chaqueta nueva")
                        .param("descripcion", "Descripción")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("Modelo creado")));

        verify(productCatalog).createProduct("Chaqueta nueva", "Descripción");
    }

    @Test
    void editingModelCallsTheProductCatalogService() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "variantes")
                        .param("editar_modelo", "1")
                        .param("id", "3")
                        .param("nombre_modelo", "Chaqueta revisada")
                        .param("descripcion", "Nueva descripción")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("Modelo actualizado")));

        verify(productCatalog).updateProduct(3, "Chaqueta revisada", "Nueva descripción");
    }

    @Test
    void deletingModelCallsTheProductCatalogService() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "variantes")
                        .param("eliminar_modelo", "1")
                        .param("id", "3")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection())
                .andExpect(request().sessionAttribute("mensaje",
                        org.hamcrest.Matchers.containsString("Modelo eliminado")));

        verify(productCatalog).deleteProduct(3);
    }

    @Test
    void deletingMaterialAndVariantDispatchesToTheirServices() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "materiales")
                        .param("eliminar_material", "1")
                        .param("id", "8")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "variantes")
                        .param("eliminar_variante", "1")
                        .param("id", "9")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());

        verify(inventory).deleteMaterial(8);
        verify(productCatalog).deleteVariant(9);
    }

    @Test
    void clientAndProviderFormsRouteCreateUpdateAndDelete() throws Exception {
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "terceros").param("accion", "crear_cliente")
                        .param("empresa_nombre", "Cliente nuevo").param("contacto", "Ana")
                        .param("telefono", "123").param("direccion", "Calle 1")
                        .param("tab_activa", "clientes").sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "terceros").param("accion", "editar_cliente")
                        .param("id", "4").param("empresa_nombre", "Cliente editado")
                        .param("contacto", "Ana").param("telefono", "456").param("direccion", "Calle 2")
                        .param("tab_activa", "clientes").sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "terceros").param("accion", "eliminar_cliente")
                        .param("id", "4").param("tab_activa", "clientes")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "terceros").param("accion", "crear_proveedor")
                        .param("nombre", "Proveedor nuevo").param("contacto", "Luis")
                        .param("telefono", "123").param("email", "proveedor@example.com")
                        .param("tab_activa", "proveedores").sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "terceros").param("accion", "editar_proveedor")
                        .param("id", "5").param("nombre", "Proveedor editado")
                        .param("contacto", "Luis").param("telefono", "456").param("email", "nuevo@example.com")
                        .param("tab_activa", "proveedores").sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "terceros").param("accion", "eliminar_proveedor")
                        .param("id", "5").param("tab_activa", "proveedores")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());

        verify(directory).saveClient(null, "Cliente nuevo", "Ana", "123", "Calle 1");
        verify(directory).saveClient(4, "Cliente editado", "Ana", "456", "Calle 2");
        verify(directory).deleteClient(4);
        verify(directory).saveProvider(null, "Proveedor nuevo", "Luis", "123", "proveedor@example.com");
        verify(directory).saveProvider(5, "Proveedor editado", "Luis", "456", "nuevo@example.com");
        verify(directory).deleteProvider(5);
    }

    @Test
    void userFormRoutesCreateAndUpdate() throws Exception {
        String password = "StrongPassword123!abc";
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "usuarios").param("accion", "crear")
                        .param("nombre", "Usuario nuevo").param("email", "new@example.com")
                        .param("rol", "almacen").param("password", password)
                        .sessionAttr("usuario_id", 1).sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "usuarios").param("accion", "editar")
                        .param("id", "7").param("nombre", "Usuario editado")
                        .param("email", "updated@example.com").param("rol", "satelite")
                        .param("password", "")
                        .sessionAttr("usuario_id", 1).sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());

        verify(userManagement).create("Usuario nuevo", "new@example.com", "almacen", password);
        verify(userManagement).update(7, "Usuario editado", "updated@example.com", "satelite", "");
    }

    @Test
    void orderCreationAndSatelliteAssignmentRouteToProductionService() throws Exception {
        when(production.createOrder(anyString(), eq(4), eq(2), eq(7))).thenReturn(true);
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "crear_op").param("confirmar_crear_op", "1")
                        .param("variante_id_confirm", "4").param("cantidad_confirm", "2")
                        .sessionAttr("usuario_id", 7).sessionAttr("rol", "administrador"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("creada exitosamente")));
        verify(production).createOrder(anyString(), eq(4), eq(2), eq(7));

        when(views.orderDetails(12)).thenReturn(Map.ofEntries(
                Map.entry("op_id", 12), Map.entry("codigo_op", "OP-12"),
                Map.entry("nombre_modelo", "Chaqueta"), Map.entry("sku", "CH-12"),
                Map.entry("nombre_taller", "Taller de prueba"),
                Map.entry("genero", "Unisex"), Map.entry("color", "Negro"),
                Map.entry("talla", "M"), Map.entry("cantidad_a_fabricar", 2),
                Map.entry("estado", "Asignada"), Map.entry("fecha_limite", "2026-12-31"),
                Map.entry("tarifa_pactada", new BigDecimal("1250.00")), Map.entry("satelite_id", 2)));
        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "remision").param("asignar_satelite", "1")
                        .param("op_id", "12").param("satelite_id", "2")
                        .param("tarifa_pactada", "1250.00").param("fecha_limite", "2026-12-31")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Asignación de taller actualizada")));
        verify(production).assignSatellite(12, 2, new BigDecimal("1250.00"), LocalDate.parse("2026-12-31"));
    }

    @Test
    void dispatchFormRoutesMultiLineCreateEditAndCancellation() throws Exception {
        when(production.cancelDispatch(14)).thenReturn(true);

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "despachos").param("registrar_despacho", "1")
                        .param("cliente_id", "2").param("variante_id", "6", "7")
                        .param("cantidad", "3", "2").param("observaciones", "Prueba")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "despachos").param("actualizar_despacho", "1")
                        .param("despacho_id", "14").param("codigo_despacho", "DESP-14")
                        .param("cliente_id", "2").param("variante_id_edit", "7", "8")
                        .param("cantidad_edit", "4", "1").param("observaciones", "Editado")
                        .sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/app").with(csrf())
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .param("action", "despachos").param("anular_despacho", "1")
                        .param("despacho_id", "14").sessionAttr("rol", "administrador"))
                .andExpect(status().is3xxRedirection());

        verify(production).createDispatch(anyString(), eq(2), eq(List.of(
                new ProductionService.DispatchLine(6, 3),
                new ProductionService.DispatchLine(7, 2))), eq("Prueba"));
        verify(production).updateDispatch(14, "DESP-14", 2, List.of(
                new ProductionService.DispatchLine(7, 4),
                new ProductionService.DispatchLine(8, 1)), "Editado");
        verify(production).cancelDispatch(14);
    }

    @Test
    void dispatchEditPageLoadsEveryExistingLine() throws Exception {
        Map<String, Object> firstItem = Map.ofEntries(
                Map.entry("despacho_id", 14), Map.entry("codigo_despacho", "DESP-14"),
                Map.entry("fecha_despacho", "2026-04-12"), Map.entry("observaciones", "Prueba"),
                Map.entry("cliente_id", 2), Map.entry("empresa_nombre", "Cliente"),
                Map.entry("nombre_modelo", "Chaqueta"), Map.entry("variante_id", 6),
                Map.entry("sku", "SKU-6"), Map.entry("genero", "Unisex"),
                Map.entry("color", "Negro"), Map.entry("talla", "M"), Map.entry("cantidad", 3));
        Map<String, Object> secondItem = new java.util.HashMap<>(firstItem);
        secondItem.put("variante_id", 7);
        secondItem.put("cantidad", 2);
        when(views.dispatchDetailsById(14)).thenReturn(List.of(firstItem, secondItem));

        var result = mockMvc.perform(get("/app").param("action", "despachos").param("edit_id", "14")
                        .with(user("admin@fabrica.com").roles("ADMINISTRADOR"))
                        .sessionAttr("usuario_id", 1).sessionAttr("rol", "administrador"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Editar despacho")))
                .andReturn();

        assertEquals(2L, Pattern.compile("name=\"cantidad_edit\"\\s+value=\"[0-9]+\"")
                .matcher(result.getResponse().getContentAsString()).results().count());
        verify(views).dispatchDetailsById(14);
    }
}
