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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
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

        assertEquals(1, usuarios.findByEmail("operador@example.com").orElseThrow().getId());
        assertEquals(1, recetas.findAllByVariante_Id(variant.getId()).size());
        assertEquals(1, detalles.findAllByDespacho_Id(savedDispatch.getId()).size());
    }
}
