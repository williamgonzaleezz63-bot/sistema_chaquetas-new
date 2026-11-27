package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.entity.Material;
import com.ejemplo.derosoft.persistence.entity.MovimientoInventario;
import com.ejemplo.derosoft.persistence.entity.Proveedor;
import com.ejemplo.derosoft.persistence.entity.Usuario;
import com.ejemplo.derosoft.persistence.repository.MaterialRepository;
import com.ejemplo.derosoft.persistence.repository.MovimientoInventarioRepository;
import com.ejemplo.derosoft.persistence.repository.ProveedorRepository;
import com.ejemplo.derosoft.persistence.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

@Service
public class InventoryService {
    private static final Set<String> UNITS = Set.of("metros", "unidades", "rollos", "carretes");

    private final MaterialRepository materiales;
    private final ProveedorRepository proveedores;
    private final UsuarioRepository usuarios;
    private final MovimientoInventarioRepository movimientos;

    public InventoryService(MaterialRepository materiales, ProveedorRepository proveedores,
                            UsuarioRepository usuarios, MovimientoInventarioRepository movimientos) {
        this.materiales = materiales;
        this.proveedores = proveedores;
        this.usuarios = usuarios;
        this.movimientos = movimientos;
    }

    @Transactional
    public Material createMaterial(String code, String name, String unit, BigDecimal stock,
                                   BigDecimal minimum, Integer providerId, int userId) {
        validateMaterial(code, name, unit, stock, minimum);
        Material material = new Material();
        material.setCodigo(code.trim());
        material.setNombre(name.trim());
        material.setUnidadMedida(unit);
        material.setStockDisponible(stock);
        material.setStockMinimo(minimum);
        material.setProveedor(findProvider(providerId));
        material = materiales.save(material);
        if (stock.signum() > 0) {
            saveMovement(material, findUser(userId), "Entrada Pedido", stock,
                    BigDecimal.ZERO, stock, "Ingreso e inventario inicial");
        }
        return material;
    }

    @Transactional
    public Material updateMaterial(int id, String code, String name, String unit, BigDecimal stock,
                                   BigDecimal minimum, Integer providerId, int userId, String note) {
        if (id <= 0) {
            throw new IllegalArgumentException("Selecciona un material válido.");
        }
        validateMaterial(code, name, unit, stock, minimum);
        Material material = materiales.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("El material no existe."));
        BigDecimal previousStock = material.getStockDisponible();
        material.setCodigo(code.trim());
        material.setNombre(name.trim());
        material.setUnidadMedida(unit);
        material.setStockDisponible(stock);
        material.setStockMinimo(minimum);
        material.setProveedor(findProvider(providerId));
        material = materiales.save(material);
        if (previousStock.compareTo(stock) != 0) {
            String type = stock.compareTo(previousStock) > 0 ? "Entrada Pedido" : "Ajuste Manual";
            BigDecimal difference = stock.subtract(previousStock).abs();
            saveMovement(material, findUser(userId), type, difference,
                    previousStock, stock, note);
        }
        return material;
    }

    @Transactional
    public void deleteMaterial(int id) {
        if (id <= 0 || !materiales.existsById(id)) {
            throw new IllegalArgumentException("Selecciona un material válido.");
        }
        materiales.deleteById(id);
    }

    private Proveedor findProvider(Integer providerId) {
        return providerId == null ? null : proveedores.findById(providerId)
                .orElseThrow(() -> new IllegalArgumentException("El proveedor seleccionado no existe."));
    }

    private Usuario findUser(int userId) {
        return usuarios.findById(userId)
                .orElseThrow(() -> new IllegalStateException("El usuario de la sesión ya no existe."));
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

    private static void validateMaterial(String code, String name, String unit,
                                         BigDecimal stock, BigDecimal minimum) {
        if (code == null || code.isBlank() || name == null || name.isBlank()
                || !UNITS.contains(unit) || stock == null || minimum == null
                || stock.signum() < 0 || minimum.signum() < 0) {
            throw new IllegalArgumentException("Completa los datos del material con valores válidos.");
        }
    }
}
