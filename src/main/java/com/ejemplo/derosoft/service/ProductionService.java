package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.entity.BomReceta;
import com.ejemplo.derosoft.persistence.entity.Cliente;
import com.ejemplo.derosoft.persistence.entity.Despacho;
import com.ejemplo.derosoft.persistence.entity.DespachoDetalle;
import com.ejemplo.derosoft.persistence.entity.Material;
import com.ejemplo.derosoft.persistence.entity.MovimientoInventario;
import com.ejemplo.derosoft.persistence.entity.OrdenProduccion;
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
import com.ejemplo.derosoft.persistence.repository.SateliteRepository;
import com.ejemplo.derosoft.persistence.repository.UsuarioRepository;
import com.ejemplo.derosoft.persistence.repository.VarianteProductoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@Service
public class ProductionService {
    private static final Set<String> ORDER_STATES =
            Set.of("Pendiente", "Asignada", "En Produccion", "Finalizada", "Entregada");

    private final OrdenProduccionRepository ordenes;
    private final VarianteProductoRepository variantes;
    private final BomRecetaRepository recetas;
    private final MaterialRepository materiales;
    private final MovimientoInventarioRepository movimientos;
    private final UsuarioRepository usuarios;
    private final SateliteRepository satelites;
    private final ClienteRepository clientes;
    private final DespachoRepository despachos;
    private final DespachoDetalleRepository detalles;

    public ProductionService(OrdenProduccionRepository ordenes, VarianteProductoRepository variantes,
                            BomRecetaRepository recetas, MaterialRepository materiales,
                            MovimientoInventarioRepository movimientos, UsuarioRepository usuarios,
                            SateliteRepository satelites, ClienteRepository clientes,
                            DespachoRepository despachos, DespachoDetalleRepository detalles) {
        this.ordenes = ordenes;
        this.variantes = variantes;
        this.recetas = recetas;
        this.materiales = materiales;
        this.movimientos = movimientos;
        this.usuarios = usuarios;
        this.satelites = satelites;
        this.clientes = clientes;
        this.despachos = despachos;
        this.detalles = detalles;
    }

    @Transactional
    public boolean changeOrderState(int orderId, String newState) {
        if (orderId <= 0 || newState == null || !ORDER_STATES.contains(newState)) {
            throw new IllegalArgumentException("Selecciona un estado válido para una orden.");
        }
        OrdenProduccion order = ordenes.findByIdForUpdate(orderId).orElse(null);
        if (order == null) {
            return false;
        }
        String oldState = order.getEstado();
        if (("Finalizada".equals(oldState) && !"Finalizada".equals(newState)
                && !"Entregada".equals(newState))
                || ("Entregada".equals(oldState) && !"Entregada".equals(newState))) {
            return false;
        }
        if ("Finalizada".equals(newState)
                && !"Finalizada".equals(oldState) && !"Entregada".equals(oldState)) {
            VarianteProducto variant = variantes.findByIdForUpdate(order.getVariante().getId())
                    .orElseThrow(() -> new IllegalStateException("La variante de la orden no existe."));
            int currentStock = variant.getStockProductoTerminado() == null
                    ? 0 : variant.getStockProductoTerminado();
            variant.setStockProductoTerminado(Math.addExact(currentStock, order.getCantidadAFabricar()));
            variantes.save(variant);
        }
        order.setEstado(newState);
        ordenes.save(order);
        return true;
    }

    @Transactional
    public boolean createOrder(String code, int variantId, int quantity, int userId) {
        if (quantity <= 0) {
            return false;
        }
        VarianteProducto variant = variantes.findById(variantId)
                .orElseThrow(() -> new IllegalArgumentException("La variante seleccionada no existe."));
        List<BomReceta> recipe = recetas.findAllByVariante_Id(variantId);
        if (recipe.isEmpty()) {
            return false;
        }

        Map<Integer, MaterialRequirement> requirementsByMaterial = new TreeMap<>();
        for (BomReceta line : recipe.stream()
                .sorted(Comparator.comparing(line -> line.getMaterial().getId())).toList()) {
            Material material = materiales.findByIdForUpdate(line.getMaterial().getId())
                    .orElseThrow(() -> new IllegalStateException("Un material de la receta no existe."));
            BigDecimal required = line.getCantidadRequerida().multiply(BigDecimal.valueOf(quantity));
            MaterialRequirement existing = requirementsByMaterial.get(material.getId());
            requirementsByMaterial.put(material.getId(), new MaterialRequirement(material,
                    existing == null ? required : existing.quantity().add(required)));
        }

        List<MaterialRequirement> requirements = new ArrayList<>(requirementsByMaterial.values());
        for (MaterialRequirement requirement : requirements) {
            if (requirement.material().getStockDisponible().compareTo(requirement.quantity()) < 0) {
                return false;
            }
        }

        OrdenProduccion order = new OrdenProduccion();
        order.setCodigoOp(code);
        order.setVariante(variant);
        order.setCantidadAFabricar(quantity);
        order.setEstado("Pendiente");
        order.setTarifaPactada(BigDecimal.ZERO);
        ordenes.save(order);

        Usuario user = usuarios.findById(userId)
                .orElseThrow(() -> new IllegalStateException("El usuario de la sesión ya no existe."));
        for (MaterialRequirement requirement : requirements) {
            Material material = requirement.material();
            BigDecimal previousStock = material.getStockDisponible();
            BigDecimal newStock = previousStock.subtract(requirement.quantity());
            material.setStockDisponible(newStock);
            materiales.save(material);
            saveMovement(material, user, "Salida Produccion", requirement.quantity(),
                    previousStock, newStock, "Descuento automático por creación de " + code);
        }
        return true;
    }

    @Transactional
    public boolean cancelOrder(int orderId, int userId) {
        if (orderId <= 0) {
            return false;
        }
        OrdenProduccion order = ordenes.findByIdForUpdate(orderId).orElse(null);
        if (order == null || !"Pendiente".equals(order.getEstado())) {
            return false;
        }

        String consumptionNote = "Descuento automático por creación de " + order.getCodigoOp();
        List<MovimientoInventario> consumption = movimientos.findAllByTipoMovimientoAndObservacion(
                "Salida Produccion", consumptionNote);
        if (consumption.isEmpty()) {
            throw new IllegalStateException("No se encontró el consumo de materiales; la OP no se canceló.");
        }
        Usuario user = usuarios.findById(userId)
                .orElseThrow(() -> new IllegalStateException("El usuario de la sesión ya no existe."));

        Map<Integer, BigDecimal> quantitiesByMaterial = new TreeMap<>();
        for (MovimientoInventario movement : consumption) {
            if (movement.getCantidad() == null || movement.getCantidad().signum() <= 0) {
                throw new IllegalStateException("El historial de consumo de la OP no es válido.");
            }
            quantitiesByMaterial.merge(movement.getMaterial().getId(),
                    movement.getCantidad(), BigDecimal::add);
        }

        String returnNote = "Devolución por cancelación de " + order.getCodigoOp();
        for (Map.Entry<Integer, BigDecimal> entry : quantitiesByMaterial.entrySet()) {
            Material material = materiales.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new IllegalStateException("Un material consumido por la OP no existe."));
            BigDecimal previousStock = material.getStockDisponible();
            BigDecimal newStock = previousStock.add(entry.getValue());
            material.setStockDisponible(newStock);
            materiales.save(material);
            saveMovement(material, user, "Entrada Pedido", entry.getValue(),
                    previousStock, newStock, returnNote);
        }

        ordenes.delete(order);
        return true;
    }

    @Transactional
    public void assignSatellite(int orderId, int satelliteId, BigDecimal rate, LocalDate deadline) {
        if (orderId <= 0 || satelliteId <= 0 || rate == null || rate.signum() < 0 || deadline == null) {
            throw new IllegalArgumentException("La fecha, tarifa o selección del taller no es válida.");
        }
        OrdenProduccion order = ordenes.findByIdForUpdate(orderId)
                .orElseThrow(() -> new IllegalArgumentException("La orden seleccionada no existe."));
        Satelite satellite = satelites.findById(satelliteId)
                .orElseThrow(() -> new IllegalArgumentException("El taller seleccionado no existe."));
        order.setSatelite(satellite);
        order.setTarifaPactada(rate);
        order.setFechaLimite(deadline);
        if ("Pendiente".equals(order.getEstado())) {
            order.setEstado("Asignada");
        }
        ordenes.save(order);
    }

    @Transactional
    public boolean createDispatch(String code, int clientId, int variantId, int quantity, String notes) {
        createDispatch(code, clientId, List.of(new DispatchLine(variantId, quantity)), notes);
        return true;
    }

    @Transactional
    public Despacho createDispatch(String code, int clientId, List<DispatchLine> items, String notes) {
        validateDispatch(code, clientId, items);
        Cliente client = clientes.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("El cliente seleccionado no existe."));
        Map<Integer, VarianteProducto> lockedVariants = lockDispatchVariants(items, List.of());
        ensureDispatchStock(items, lockedVariants, Map.of());

        Despacho dispatch = new Despacho();
        dispatch.setCodigoDespacho(code);
        dispatch.setCliente(client);
        dispatch.setObservaciones(notes);
        dispatch = despachos.save(dispatch);

        for (DispatchLine item : items) {
            VarianteProducto variant = lockedVariants.get(item.variantId());
            variant.setStockProductoTerminado(valueOrZero(variant.getStockProductoTerminado()) - item.quantity());
            variantes.save(variant);
            saveDispatchDetail(dispatch, variant, item.quantity());
        }
        return dispatch;
    }

    @Transactional
    public Despacho updateDispatch(int dispatchId, String code, int clientId, List<DispatchLine> items,
                                  String notes) {
        validateDispatch(code, clientId, items);
        if (dispatchId <= 0) {
            throw new IllegalArgumentException("Selecciona un despacho válido.");
        }
        Despacho dispatch = despachos.findByIdForUpdate(dispatchId)
                .orElseThrow(() -> new IllegalArgumentException("El despacho no existe."));
        Cliente client = clientes.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("El cliente seleccionado no existe."));
        List<DespachoDetalle> oldDetails = detalles.findAllByDespacho_Id(dispatchId);
        Map<Integer, Integer> previousQuantities = new TreeMap<>();
        for (DespachoDetalle detail : oldDetails) {
            previousQuantities.merge(detail.getVariante().getId(), detail.getCantidad(), Math::addExact);
        }

        Map<Integer, VarianteProducto> lockedVariants = lockDispatchVariants(items,
                previousQuantities.keySet().stream().toList());
        ensureDispatchStock(items, lockedVariants, previousQuantities);

        dispatch.setCodigoDespacho(code);
        dispatch.setCliente(client);
        dispatch.setObservaciones(notes);
        despachos.save(dispatch);
        detalles.deleteAll(oldDetails);
        Map<Integer, Integer> requestedQuantities = dispatchQuantities(items);
        for (Map.Entry<Integer, VarianteProducto> entry : lockedVariants.entrySet()) {
            int restored = Math.addExact(valueOrZero(entry.getValue().getStockProductoTerminado()),
                    previousQuantities.getOrDefault(entry.getKey(), 0));
            int finalStock = Math.subtractExact(restored, requestedQuantities.getOrDefault(entry.getKey(), 0));
            entry.getValue().setStockProductoTerminado(finalStock);
            variantes.save(entry.getValue());
        }
        for (DispatchLine item : items) {
            saveDispatchDetail(dispatch, lockedVariants.get(item.variantId()), item.quantity());
        }
        return dispatch;
    }

    @Transactional
    public boolean cancelDispatch(int dispatchId) {
        if (dispatchId <= 0 || despachos.findByIdForUpdate(dispatchId).isEmpty()) {
            return false;
        }
        List<DespachoDetalle> dispatchDetails = detalles.findAllByDespacho_Id(dispatchId);
        if (dispatchDetails.isEmpty()) {
            return false;
        }

        Map<Integer, Integer> quantitiesByVariant = new TreeMap<>();
        for (DespachoDetalle detail : dispatchDetails) {
            quantitiesByVariant.merge(detail.getVariante().getId(), detail.getCantidad(), Math::addExact);
        }
        for (Map.Entry<Integer, Integer> entry : quantitiesByVariant.entrySet()) {
            VarianteProducto variant = variantes.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new IllegalStateException("Una variante del despacho no existe."));
            variant.setStockProductoTerminado(Math.addExact(
                    valueOrZero(variant.getStockProductoTerminado()), entry.getValue()));
            variantes.save(variant);
        }

        detalles.deleteAll(dispatchDetails);
        despachos.deleteById(dispatchId);
        return true;
    }

    private Map<Integer, VarianteProducto> lockDispatchVariants(List<DispatchLine> items,
                                                                 List<Integer> previousVariantIds) {
        Map<Integer, VarianteProducto> lockedVariants = new TreeMap<>();
        java.util.Set<Integer> ids = new java.util.TreeSet<>(previousVariantIds);
        items.forEach(item -> ids.add(item.variantId()));
        for (Integer id : ids) {
            VarianteProducto variant = variantes.findByIdForUpdate(id)
                    .orElseThrow(() -> new IllegalArgumentException("Una variante del despacho no existe."));
            lockedVariants.put(id, variant);
        }
        return lockedVariants;
    }

    private static void ensureDispatchStock(List<DispatchLine> items,
                                            Map<Integer, VarianteProducto> lockedVariants,
                                            Map<Integer, Integer> previousQuantities) {
        Map<Integer, Integer> requestedQuantities = dispatchQuantities(items);
        for (Map.Entry<Integer, Integer> entry : requestedQuantities.entrySet()) {
            VarianteProducto variant = lockedVariants.get(entry.getKey());
            int availableAfterRestore = Math.addExact(
                    valueOrZero(variant.getStockProductoTerminado()),
                    previousQuantities.getOrDefault(entry.getKey(), 0));
            if (availableAfterRestore < entry.getValue()) {
                throw new IllegalArgumentException("No hay existencias suficientes para el despacho.");
            }
        }
    }

    private static Map<Integer, Integer> dispatchQuantities(List<DispatchLine> items) {
        Map<Integer, Integer> quantities = new TreeMap<>();
        for (DispatchLine item : items) {
            quantities.merge(item.variantId(), item.quantity(), Math::addExact);
        }
        return quantities;
    }

    private static void validateDispatch(String code, int clientId, List<DispatchLine> items) {
        if (code == null || code.isBlank() || code.length() > 20 || clientId <= 0
                || items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Completa los datos del despacho.");
        }
        for (DispatchLine item : items) {
            if (item == null || item.variantId() <= 0 || item.quantity() <= 0) {
                throw new IllegalArgumentException("Las variantes y cantidades del despacho no son válidas.");
            }
        }
    }

    private void saveDispatchDetail(Despacho dispatch, VarianteProducto variant, int quantity) {
        DespachoDetalle detail = new DespachoDetalle();
        detail.setDespacho(dispatch);
        detail.setVariante(variant);
        detail.setCantidad(quantity);
        detalles.save(detail);
    }

    private void saveMovement(Material material, Usuario user, String type, BigDecimal quantity,
                              BigDecimal previousStock, BigDecimal newStock, String note) {
        MovimientoInventario movement = new MovimientoInventario();
        movement.setMaterial(material);
        movement.setUsuario(user);
        movement.setTipoMovimiento(type);
        movement.setCantidad(quantity);
        movement.setStockAnterior(previousStock);
        movement.setStockNuevo(newStock);
        movement.setObservacion(note);
        movimientos.save(movement);
    }

    private static int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private record MaterialRequirement(Material material, BigDecimal quantity) {
    }

    public record DispatchLine(int variantId, int quantity) {
    }
}
