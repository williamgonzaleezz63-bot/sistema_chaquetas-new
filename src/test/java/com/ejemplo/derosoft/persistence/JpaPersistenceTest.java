package com.ejemplo.derosoft.persistence;

import com.ejemplo.derosoft.persistence.entity.BomReceta;
import com.ejemplo.derosoft.persistence.entity.Cliente;
import com.ejemplo.derosoft.persistence.entity.Despacho;
import com.ejemplo.derosoft.persistence.entity.DespachoDetalle;
import com.ejemplo.derosoft.persistence.entity.Material;
import com.ejemplo.derosoft.persistence.entity.MovimientoInventario;
import com.ejemplo.derosoft.persistence.entity.OrdenProduccion;
import com.ejemplo.derosoft.persistence.entity.Producto;
import com.ejemplo.derosoft.persistence.entity.Proveedor;
import com.ejemplo.derosoft.persistence.entity.Satelite;
import com.ejemplo.derosoft.persistence.entity.Usuario;
import com.ejemplo.derosoft.persistence.entity.VarianteProducto;
import com.ejemplo.derosoft.persistence.repository.BomRecetaRepository;
import com.ejemplo.derosoft.persistence.repository.ClienteRepository;
import com.ejemplo.derosoft.persistence.repository.DespachoDetalleRepository;
import com.ejemplo.derosoft.persistence.repository.DespachoRepository;
import com.ejemplo.derosoft.persistence.repository.MaterialRepository;
import com.ejemplo.derosoft.persistence.repository.MovimientoInventarioRepository;
import com.ejemplo.derosoft.persistence.repository.OrdenProduccionRepository;
import com.ejemplo.derosoft.persistence.repository.ProductoRepository;
import com.ejemplo.derosoft.persistence.repository.ProveedorRepository;
import com.ejemplo.derosoft.persistence.repository.SateliteRepository;
import com.ejemplo.derosoft.persistence.repository.UsuarioRepository;
import com.ejemplo.derosoft.persistence.repository.VarianteProductoRepository;
import com.ejemplo.derosoft.service.InventoryService;
import com.ejemplo.derosoft.service.BusinessDirectoryService;
import com.ejemplo.derosoft.service.ProductCatalogService;
import com.ejemplo.derosoft.service.ProductionService;
import com.ejemplo.derosoft.service.UserManagementService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({InventoryService.class, ProductCatalogService.class, ProductionService.class,
        BusinessDirectoryService.class, UserManagementService.class,
        JpaPersistenceTest.PasswordEncoderTestConfiguration.class})
class JpaPersistenceTest {
    @Autowired private UsuarioRepository usuarios;
    @Autowired private ProveedorRepository proveedores;
    @Autowired private SateliteRepository satelites;
    @Autowired private ClienteRepository clientes;
    @Autowired private MaterialRepository materiales;
    @Autowired private ProductoRepository productos;
    @Autowired private VarianteProductoRepository variantes;
    @Autowired private BomRecetaRepository recetas;
    @Autowired private OrdenProduccionRepository ordenes;
    @Autowired private DespachoRepository despachos;
    @Autowired private DespachoDetalleRepository detalles;
    @Autowired private MovimientoInventarioRepository movimientos;
    @Autowired private InventoryService inventory;
    @Autowired private ProductCatalogService catalog;
    @Autowired private ProductionService production;
    @Autowired private BusinessDirectoryService directory;
    @Autowired private UserManagementService userManagement;

    @Test
    void persistsAllMappedTablesAndTheirForeignKeyRelationships() {
        Usuario user = usuarios.save(new Usuario("Operador", "operador@example.com", "hash", "almacen"));
        Proveedor provider = proveedores.save(new Proveedor("Proveedor", "", "", ""));
        Satelite satellite = new Satelite();
        satellite.setNombreTaller("Taller de prueba");
        satellite = satelites.save(satellite);
        Cliente client = clientes.save(new Cliente("Cliente", "", "", ""));

        Material material = new Material();
        material.setCodigo("MAT-TEST");
        material.setNombre("Tela");
        material.setUnidadMedida("metros");
        material.setStockDisponible(new BigDecimal("10.00"));
        material.setStockMinimo(new BigDecimal("1.00"));
        material.setProveedor(provider);
        material = materiales.save(material);

        Producto product = new Producto();
        product.setNombreModelo("Chaqueta de prueba");
        product = productos.save(product);

        VarianteProducto variant = new VarianteProducto();
        variant.setProducto(product);
        variant.setSku("SKU-TEST");
        variant.setGenero("Unisex");
        variant.setColor("Azul");
        variant.setTalla("M");
        variant.setStockProductoTerminado(0);
        variant = variantes.save(variant);

        BomReceta recipe = new BomReceta();
        recipe.setVariante(variant);
        recipe.setMaterial(material);
        recipe.setCantidadRequerida(new BigDecimal("2.00"));
        recetas.save(recipe);

        OrdenProduccion order = new OrdenProduccion();
        order.setCodigoOp("OP-TEST");
        order.setVariante(variant);
        order.setSatelite(satellite);
        order.setCantidadAFabricar(2);
        order.setEstado("Pendiente");
        order.setTarifaPactada(BigDecimal.ZERO);
        ordenes.save(order);

        Despacho dispatch = new Despacho();
        dispatch.setCodigoDespacho("DESP-TEST");
        dispatch.setCliente(client);
        Despacho savedDispatch = despachos.save(dispatch);

        DespachoDetalle detail = new DespachoDetalle();
        detail.setDespacho(savedDispatch);
        detail.setVariante(variant);
        detail.setCantidad(1);
        detalles.save(detail);

        MovimientoInventario movement = new MovimientoInventario();
        movement.setMaterial(material);
        movement.setUsuario(user);
        movement.setTipoMovimiento("Entrada Pedido");
        movement.setCantidad(BigDecimal.ONE);
        movement.setStockAnterior(BigDecimal.ZERO);
        movement.setStockNuevo(BigDecimal.ONE);
        movimientos.save(movement);

        assertEquals("Operador", usuarios.findByEmail("operador@example.com").orElseThrow().getNombre());
        assertEquals(1, recetas.findAllByVariante_Id(variant.getId()).size());
        assertEquals(1, detalles.findAllByDespacho_Id(savedDispatch.getId()).size());
    }

    @Test
    void updatesMaterialFieldsWithoutCreatingAnUnnecessaryStockMovement() {
        Material material = new Material();
        material.setCodigo("MAT-UPDATE");
        material.setNombre("Tela anterior");
        material.setUnidadMedida("metros");
        material.setStockDisponible(new BigDecimal("10.00"));
        material.setStockMinimo(new BigDecimal("1.00"));
        material = materiales.saveAndFlush(material);

        inventory.updateMaterial(material.getId(), "MAT-UPDATED", "Tela actualizada", "metros",
                new BigDecimal("10.00"), new BigDecimal("1.00"), null, 1, "Edición");

        Material updated = materiales.findById(material.getId()).orElseThrow();
        assertEquals("MAT-UPDATED", updated.getCodigo());
        assertEquals("Tela actualizada", updated.getNombre());
        assertEquals(0, movimientos.count());
    }

    @Test
    void updatesVariantAndReplacesItsBomLines() {
        Producto product = new Producto();
        product.setNombreModelo("Modelo actualizable");
        product = productos.saveAndFlush(product);

        Material oldMaterial = new Material();
        oldMaterial.setCodigo("MAT-OLD");
        oldMaterial.setNombre("Material anterior");
        oldMaterial.setUnidadMedida("metros");
        oldMaterial.setStockDisponible(BigDecimal.TEN);
        oldMaterial = materiales.saveAndFlush(oldMaterial);

        Material newMaterial = new Material();
        newMaterial.setCodigo("MAT-NEW");
        newMaterial.setNombre("Material nuevo");
        newMaterial.setUnidadMedida("metros");
        newMaterial.setStockDisponible(BigDecimal.TEN);
        newMaterial = materiales.saveAndFlush(newMaterial);

        VarianteProducto variant = new VarianteProducto();
        variant.setProducto(product);
        variant.setSku("SKU-OLD");
        variant.setGenero("Hombre");
        variant.setColor("Negro");
        variant.setTalla("M");
        variant.setStockProductoTerminado(0);
        variant = variantes.saveAndFlush(variant);

        BomReceta oldRecipe = new BomReceta();
        oldRecipe.setVariante(variant);
        oldRecipe.setMaterial(oldMaterial);
        oldRecipe.setCantidadRequerida(BigDecimal.ONE);
        recetas.saveAndFlush(oldRecipe);

        catalog.saveVariant(variant.getId(), product.getId(), "SKU-UPDATED", "Mujer", "Azul", "L",
                java.util.List.of(new ProductCatalogService.RecipeLine(newMaterial.getId(),
                        new BigDecimal("2.50"))));

        VarianteProducto updated = variantes.findById(variant.getId()).orElseThrow();
        assertEquals("SKU-UPDATED", updated.getSku());
        assertEquals("Mujer", updated.getGenero());
        assertEquals(1, recetas.findAllByVariante_Id(variant.getId()).size());
        assertEquals(newMaterial.getId(), recetas.findAllByVariante_Id(variant.getId()).getFirst()
                .getMaterial().getId());
    }

    @Test
    void changingOrderToFinishedUpdatesStateAndFinishedStock() {
        Producto product = new Producto();
        product.setNombreModelo("Modelo terminado");
        product = productos.saveAndFlush(product);

        VarianteProducto variant = new VarianteProducto();
        variant.setProducto(product);
        variant.setSku("SKU-FINISHED");
        variant.setGenero("Unisex");
        variant.setColor("Gris");
        variant.setTalla("M");
        variant.setStockProductoTerminado(3);
        variant = variantes.saveAndFlush(variant);

        OrdenProduccion order = new OrdenProduccion();
        order.setCodigoOp("OP-FINISHED");
        order.setVariante(variant);
        order.setCantidadAFabricar(4);
        order.setEstado("En Produccion");
        order.setTarifaPactada(BigDecimal.ZERO);
        order = ordenes.saveAndFlush(order);

        boolean changed = production.changeOrderState(order.getId(), "Finalizada");

        assertTrue(changed);
        assertEquals("Finalizada", ordenes.findById(order.getId()).orElseThrow().getEstado());
        assertEquals(7, variantes.findById(variant.getId()).orElseThrow().getStockProductoTerminado());
    }

    @Test
    void cancellingPendingOrderReturnsMaterialsAndDeletesTheOrder() {
        Usuario user = usuarios.saveAndFlush(
                new Usuario("Operador", "cancelador@example.com", "hash", "administrador"));
        Material material = new Material();
        material.setCodigo("MAT-CANCEL");
        material.setNombre("Tela para cancelar");
        material.setUnidadMedida("metros");
        material.setStockDisponible(new BigDecimal("10.00"));
        material.setStockMinimo(BigDecimal.ZERO);
        material = materiales.saveAndFlush(material);

        Producto product = new Producto();
        product.setNombreModelo("Modelo cancelable");
        product = productos.saveAndFlush(product);

        VarianteProducto variant = new VarianteProducto();
        variant.setProducto(product);
        variant.setSku("SKU-CANCEL");
        variant.setGenero("Unisex");
        variant.setColor("Negro");
        variant.setTalla("M");
        variant.setStockProductoTerminado(0);
        variant = variantes.saveAndFlush(variant);

        BomReceta recipe = new BomReceta();
        recipe.setVariante(variant);
        recipe.setMaterial(material);
        recipe.setCantidadRequerida(new BigDecimal("2.00"));
        recetas.saveAndFlush(recipe);

        assertTrue(production.createOrder("OP-CANCEL", variant.getId(), 2, user.getId()));
        OrdenProduccion order = ordenes.findAll().getFirst();
        assertEquals(new BigDecimal("6.00"),
                materiales.findById(material.getId()).orElseThrow().getStockDisponible());

        assertTrue(production.cancelOrder(order.getId(), user.getId()));

        ordenes.flush();
        materiales.flush();
        assertFalse(ordenes.existsById(order.getId()));
        assertEquals(new BigDecimal("10.00"),
                materiales.findById(material.getId()).orElseThrow().getStockDisponible());
        assertEquals(1, movimientos.findAllByTipoMovimientoAndObservacion(
                "Entrada Pedido", "Devolución por cancelación de OP-CANCEL").size());
    }

    @Test
    void createsUpdatesAndDeletesMaterial() {
        Material material = inventory.createMaterial("MAT-CRUD", "Tela inicial", "metros",
                BigDecimal.ZERO, BigDecimal.ONE, null, 0);

        inventory.updateMaterial(material.getId(), "MAT-CRUD-UPDATED", "Tela editada", "metros",
                BigDecimal.ZERO, BigDecimal.ONE, null, 0, "Prueba de edición");
        assertEquals("Tela editada", materiales.findById(material.getId()).orElseThrow().getNombre());

        inventory.deleteMaterial(material.getId());
        assertFalse(materiales.existsById(material.getId()));
    }

    @Test
    void createsUpdatesAndDeletesClientsProvidersAndSatellites() {
        Cliente client = directory.saveClient(null, "Cliente inicial", "Contacto", "123", "Dirección");
        directory.saveClient(client.getId(), "Cliente editado", "Contacto nuevo", "456", "Otra dirección");
        assertEquals("Cliente editado", clientes.findById(client.getId()).orElseThrow().getEmpresaNombre());
        directory.deleteClient(client.getId());
        assertFalse(clientes.existsById(client.getId()));

        Proveedor provider = directory.saveProvider(null, "Proveedor inicial", "Contacto", "123", "a@b.com");
        directory.saveProvider(provider.getId(), "Proveedor editado", "Contacto nuevo", "456", "c@d.com");
        assertEquals("Proveedor editado", proveedores.findById(provider.getId()).orElseThrow().getNombre());
        directory.deleteProvider(provider.getId());
        assertFalse(proveedores.existsById(provider.getId()));

        Satelite satellite = directory.saveSatellite(null, "Taller inicial", "Encargado",
                "123", "Dirección", BigDecimal.ONE);
        directory.saveSatellite(satellite.getId(), "Taller editado", "Encargado nuevo",
                "456", "Otra dirección", new BigDecimal("2.50"));
        assertEquals("Taller editado", satelites.findById(satellite.getId()).orElseThrow().getNombreTaller());
        directory.deleteSatellite(satellite.getId());
        assertFalse(satelites.existsById(satellite.getId()));
    }

    @Test
    void createsUpdatesAndDeletesModelsVariantsAndRecipes() {
        Producto product = catalog.createProduct("Modelo inicial", "Descripción inicial");
        catalog.updateProduct(product.getId(), "Modelo editado", "Descripción editada");
        assertEquals("Modelo editado", productos.findById(product.getId()).orElseThrow().getNombreModelo());

        Material material = new Material();
        material.setCodigo("MAT-CATALOG");
        material.setNombre("Material del BOM");
        material.setUnidadMedida("metros");
        material.setStockDisponible(BigDecimal.TEN);
        material = materiales.saveAndFlush(material);

        VarianteProducto variant = catalog.saveVariant(null, product.getId(), "SKU-CATALOG-1",
                "Hombre", "Negro", "M", java.util.List.of(
                        new ProductCatalogService.RecipeLine(material.getId(), BigDecimal.ONE)));
        catalog.deleteVariant(variant.getId());
        assertFalse(variantes.existsById(variant.getId()));
        assertEquals(0, recetas.count());

        VarianteProducto secondVariant = catalog.saveVariant(null, product.getId(), "SKU-CATALOG-2",
                "Mujer", "Azul", "S", java.util.List.of(
                        new ProductCatalogService.RecipeLine(material.getId(), BigDecimal.ONE)));
        catalog.deleteProduct(product.getId());
        assertFalse(productos.existsById(product.getId()));
        assertFalse(variantes.existsById(secondVariant.getId()));
        assertEquals(0, recetas.count());
    }

    @Test
    void createsUpdatesAndDeletesUserWithoutOverwritingAnUnchangedPassword() {
        Usuario user = userManagement.create("Usuario inicial", "initial@example.com", "almacen",
                "StrongPassword123!abc");
        String encodedPassword = user.getPassword();

        userManagement.update(user.getId(), "Usuario editado", "updated@example.com", "satelite", "");
        Usuario updated = usuarios.findById(user.getId()).orElseThrow();
        assertEquals("Usuario editado", updated.getNombre());
        assertEquals(encodedPassword, updated.getPassword());

        userManagement.delete(user.getId(), 999);
        assertFalse(usuarios.existsById(user.getId()));
    }

    @Test
    void createsUpdatesAndCancelsDispatchWhileRestoringStock() {
        Cliente client = clientes.saveAndFlush(new Cliente("Cliente despacho", "", "", ""));
        Producto product = new Producto();
        product.setNombreModelo("Modelo despacho");
        product = productos.saveAndFlush(product);

        VarianteProducto variant = new VarianteProducto();
        variant.setProducto(product);
        variant.setSku("SKU-DISPATCH");
        variant.setGenero("Unisex");
        variant.setColor("Gris");
        variant.setTalla("M");
        variant.setStockProductoTerminado(8);
        variant = variantes.saveAndFlush(variant);

        Despacho dispatch = production.createDispatch("DESP-CRUD", client.getId(),
                java.util.List.of(new ProductionService.DispatchLine(variant.getId(), 2)), "Inicial");
        assertEquals(6, variantes.findById(variant.getId()).orElseThrow().getStockProductoTerminado());

        production.updateDispatch(dispatch.getId(), "DESP-CRUD-EDIT", client.getId(),
                java.util.List.of(new ProductionService.DispatchLine(variant.getId(), 3)), "Editado");
        assertEquals(5, variantes.findById(variant.getId()).orElseThrow().getStockProductoTerminado());

        assertTrue(production.cancelDispatch(dispatch.getId()));
        assertEquals(8, variantes.findById(variant.getId()).orElseThrow().getStockProductoTerminado());
        assertFalse(despachos.existsById(dispatch.getId()));
        assertEquals(0, detalles.count());
    }

    @TestConfiguration
    static class PasswordEncoderTestConfiguration {
        @Bean
        PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder(4);
        }
    }
}
