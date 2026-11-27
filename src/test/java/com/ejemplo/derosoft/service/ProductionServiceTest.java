package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.entity.BomReceta;
import com.ejemplo.derosoft.persistence.entity.Cliente;
import com.ejemplo.derosoft.persistence.entity.Despacho;
import com.ejemplo.derosoft.persistence.entity.DespachoDetalle;
import com.ejemplo.derosoft.persistence.entity.Material;
import com.ejemplo.derosoft.persistence.entity.OrdenProduccion;
import com.ejemplo.derosoft.persistence.entity.VarianteProducto;
import com.ejemplo.derosoft.persistence.repository.BomRecetaRepository;
import com.ejemplo.derosoft.persistence.repository.ClienteRepository;
import com.ejemplo.derosoft.persistence.repository.DespachoDetalleRepository;
import com.ejemplo.derosoft.persistence.repository.DespachoRepository;
import com.ejemplo.derosoft.persistence.repository.MaterialRepository;
import com.ejemplo.derosoft.persistence.repository.MovimientoInventarioRepository;
import com.ejemplo.derosoft.persistence.repository.OrdenProduccionRepository;
import com.ejemplo.derosoft.persistence.repository.SateliteRepository;
import com.ejemplo.derosoft.persistence.repository.UsuarioRepository;
import com.ejemplo.derosoft.persistence.repository.VarianteProductoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductionServiceTest {
    @Mock private OrdenProduccionRepository ordenes;
    @Mock private VarianteProductoRepository variantes;
    @Mock private BomRecetaRepository recetas;
    @Mock private MaterialRepository materiales;
    @Mock private MovimientoInventarioRepository movimientos;
    @Mock private UsuarioRepository usuarios;
    @Mock private SateliteRepository satelites;
    @Mock private ClienteRepository clientes;
    @Mock private DespachoRepository despachos;
    @Mock private DespachoDetalleRepository detalles;

    @InjectMocks
    private ProductionService service;

    @Test
    void insufficientInventoryDoesNotCreateAnOrderOrMovement() {
        VarianteProducto variant = new VarianteProducto();
        variant.setId(5);
        Material material = new Material();
        material.setId(7);
        material.setStockDisponible(new BigDecimal("1.00"));
        BomReceta recipe = new BomReceta();
        recipe.setMaterial(material);
        recipe.setCantidadRequerida(new BigDecimal("2.00"));

        when(variantes.findById(5)).thenReturn(Optional.of(variant));
        when(recetas.findAllByVariante_Id(5)).thenReturn(List.of(recipe));
        when(materiales.findByIdForUpdate(7)).thenReturn(Optional.of(material));

        boolean created = service.createOrder("OP-TEST", 5, 1, 3);

        assertFalse(created);
        verify(ordenes, never()).save(org.mockito.ArgumentMatchers.any(OrdenProduccion.class));
        verify(materiales, never()).save(material);
        verify(movimientos, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void completingAnAlreadyFinishedOrderDoesNotDuplicateFinishedStock() {
        VarianteProducto variant = new VarianteProducto();
        variant.setId(5);
        variant.setStockProductoTerminado(10);
        OrdenProduccion order = new OrdenProduccion();
        order.setVariante(variant);
        order.setCantidadAFabricar(4);
        order.setEstado("Finalizada");
        when(ordenes.findByIdForUpdate(12)).thenReturn(Optional.of(order));

        service.changeOrderState(12, "Finalizada");

        verify(variantes, never()).findByIdForUpdate(5);
        verify(ordenes).save(order);
    }

    @Test
    void finalizedOrderCannotBeReopenedAndCountedInStockAgain() {
        VarianteProducto variant = new VarianteProducto();
        variant.setId(5);
        OrdenProduccion order = new OrdenProduccion();
        order.setVariante(variant);
        order.setCantidadAFabricar(4);
        order.setEstado("Finalizada");
        when(ordenes.findByIdForUpdate(12)).thenReturn(Optional.of(order));

        assertFalse(service.changeOrderState(12, "Pendiente"));

        verify(variantes, never()).findByIdForUpdate(5);
        verify(ordenes, never()).save(order);
    }

    @Test
    void updatingDispatchRestoresOldQuantitiesBeforeApplyingNewOnes() {
        VarianteProducto variant = new VarianteProducto();
        variant.setId(5);
        variant.setStockProductoTerminado(2);
        Cliente client = new Cliente("Cliente", "", "", "");
        Despacho dispatch = new Despacho();
        DespachoDetalle previousDetail = new DespachoDetalle();
        previousDetail.setDespacho(dispatch);
        previousDetail.setVariante(variant);
        previousDetail.setCantidad(3);

        when(despachos.findByIdForUpdate(9)).thenReturn(Optional.of(dispatch));
        when(clientes.findById(4)).thenReturn(Optional.of(client));
        when(detalles.findAllByDespacho_Id(9)).thenReturn(List.of(previousDetail));
        when(variantes.findByIdForUpdate(5)).thenReturn(Optional.of(variant));

        service.updateDispatch(9, "DES-UPDATED", 4,
                List.of(new ProductionService.DispatchLine(5, 4)), "Actualización");

        assertEquals(1, variant.getStockProductoTerminado());
        verify(detalles).deleteAll(List.of(previousDetail));
        verify(detalles).save(org.mockito.ArgumentMatchers.any(DespachoDetalle.class));
    }

    @Test
    void updatingDispatchCannotOversellAfterRestoringItsPreviousLines() {
        VarianteProducto variant = new VarianteProducto();
        variant.setId(5);
        variant.setStockProductoTerminado(2);
        Cliente client = new Cliente("Cliente", "", "", "");
        Despacho dispatch = new Despacho();
        DespachoDetalle previousDetail = new DespachoDetalle();
        previousDetail.setVariante(variant);
        previousDetail.setCantidad(3);

        when(despachos.findByIdForUpdate(9)).thenReturn(Optional.of(dispatch));
        when(clientes.findById(4)).thenReturn(Optional.of(client));
        when(detalles.findAllByDespacho_Id(9)).thenReturn(List.of(previousDetail));
        when(variantes.findByIdForUpdate(5)).thenReturn(Optional.of(variant));

        assertThrows(IllegalArgumentException.class, () -> service.updateDispatch(9, "DES-UPDATED", 4,
                List.of(new ProductionService.DispatchLine(5, 6)), "Actualización"));

        verify(despachos, never()).save(dispatch);
        verify(detalles, never()).deleteAll(List.of(previousDetail));
        assertEquals(2, variant.getStockProductoTerminado());
    }
}
