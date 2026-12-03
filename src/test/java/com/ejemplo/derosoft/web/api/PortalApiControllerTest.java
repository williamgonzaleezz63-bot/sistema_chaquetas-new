package com.ejemplo.derosoft.web.api;

import com.ejemplo.derosoft.persistence.entity.Producto;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.mock.web.MockHttpSession;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {PortalApiController.class, ApiAuthController.class})
@Import({SecurityConfiguration.class, ApiExceptionHandler.class})
class PortalApiControllerTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private PortalViewService views;
    @MockitoBean private InventoryService inventory;
    @MockitoBean private BusinessDirectoryService directory;
    @MockitoBean private ProductCatalogService catalog;
    @MockitoBean private ProductionService production;
    @MockitoBean private UserManagementService users;
    @MockitoBean private OrderPlanningService planning;
    @MockitoBean private UserDetailsService userDetailsService;

    @Test
    void protectedApiReturnsJsonUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/materials"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.error").value("unauthorized"));
    }

    @Test
    void warehouseCanReadMaterialsAsJson() throws Exception {
        when(views.materialsWithProviders()).thenReturn(List.of(Map.of("codigo", "MAT-1")));

        mockMvc.perform(get("/api/v1/materials").with(user("almacen").roles("ALMACEN")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$[0].codigo").value("MAT-1"));
    }

    @Test
    void warehouseCanCreateCatalogResourceWithJsonAndCreatedLocation() throws Exception {
        Producto product = new Producto();
        product.setId(22);
        when(catalog.createProduct("Chaqueta", "Descripción")).thenReturn(product);
        when(views.productById(22)).thenReturn(Map.of("id", 22, "nombre_modelo", "Chaqueta"));

        mockMvc.perform(post("/api/v1/products").with(user("almacen").roles("ALMACEN")).with(csrf())
                        .contentType("application/json")
                        .content("{\"name\":\"Chaqueta\",\"description\":\"Descripción\"}"))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.id").value(22))
                .andExpect(header().string("Location", "/api/v1/products/22"));
    }

    @Test
    void warehouseCannotAccessUserAdministrationApi() throws Exception {
        mockMvc.perform(get("/api/v1/users").with(user("almacen").roles("ALMACEN")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("forbidden"));
    }

    @Test
    void warehouseCannotDeleteMaterialThroughApi() throws Exception {
        mockMvc.perform(delete("/api/v1/materials/7")
                        .with(user("almacen").roles("ALMACEN"))
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("forbidden"));

        verifyNoInteractions(inventory);
    }

    @Test
    void administratorCanDeleteMaterialThroughApi() throws Exception {
        mockMvc.perform(delete("/api/v1/materials/7")
                        .with(user("admin").roles("ADMINISTRADOR"))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        verify(inventory).deleteMaterial(7);
    }

    @Test
    void apiRejectsPostWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/api/v1/materials")
                        .with(user("almacen").roles("ALMACEN"))
                        .contentType("application/json")
                        .content("{\"code\":\"MAT-2\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/json"));

        verifyNoInteractions(inventory);
    }

    @Test
    void csrfEndpointIsPublicAndReturnsTokenMetadata() throws Exception {
        mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.headerName").isNotEmpty())
                .andExpect(jsonPath("$.parameterName").isNotEmpty());
    }

    @Test
    void apiLoginReturnsUnauthorizedJsonForInvalidCredentials() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType("application/json")
                        .content("{\"email\":\"missing@example.com\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid_credentials"));
    }

    @Test
    void apiLoginCreatesAnAuthenticatedServerSession() throws Exception {
        Usuario account = new Usuario("Admin", "admin@example.com",
                passwordEncoder.encode("LongSecure#Pass9"), "administrador");
        when(userDetailsService.loadUserByUsername("admin@example.com"))
                .thenReturn(new PortalUserDetails(account));

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType("application/json")
                        .content("{\"email\":\"admin@example.com\",\"password\":\"LongSecure#Pass9\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@example.com"))
                .andExpect(jsonPath("$.role").value("administrador"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        mockMvc.perform(get("/api/v1/auth/session").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@example.com"));
    }
}
