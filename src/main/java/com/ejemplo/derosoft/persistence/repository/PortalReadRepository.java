package com.ejemplo.derosoft.persistence.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public class PortalReadRepository {
    private final JdbcTemplate jdbc;

    public PortalReadRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int pendingOrderCount() {
        return count("SELECT COUNT(*) FROM ordenes_produccion WHERE estado = 'Pendiente'");
    }

    public int productionOrderCount() {
        return count("SELECT COUNT(*) FROM ordenes_produccion WHERE estado IN ('Asignada', 'En Produccion')");
    }

    public int finishedOrderCount() {
        return count("SELECT COUNT(*) FROM ordenes_produccion WHERE estado = 'Finalizada'");
    }

    public int lowStockMaterialCount() {
        return count("SELECT COUNT(*) FROM materiales WHERE stock_disponible <= stock_minimo");
    }

    public List<Map<String, Object>> dashboardOrders() {
        return select("""
                SELECT op.id, op.codigo_op, op.cantidad_a_fabricar, op.estado, op.tarifa_pactada,
                       op.fecha_creacion, op.fecha_limite, p.nombre_modelo, v.genero, v.color, v.talla, v.sku,
                       COALESCE(s.nombre_taller, 'Sin Asignar') AS taller,
                       CASE WHEN op.fecha_limite < CURDATE()
                                 AND op.estado NOT IN ('Finalizada', 'Entregada') THEN 1 ELSE 0 END AS vencida
                FROM ordenes_produccion op
                JOIN variantes_producto v ON op.variante_id = v.id
                JOIN productos p ON v.producto_id = p.id
                LEFT JOIN satelites s ON op.satelite_id = s.id
                ORDER BY op.fecha_creacion DESC
                """);
    }

    public List<Map<String, Object>> orderVariants() {
        return select("""
                SELECT v.id, p.nombre_modelo, v.genero, v.color, v.talla, v.sku
                FROM variantes_producto v JOIN productos p ON v.producto_id = p.id
                ORDER BY p.nombre_modelo ASC
                """);
    }

    public Map<String, Object> selectedVariant(int variantId) {
        return selectOne("""
                SELECT v.id, p.nombre_modelo, v.genero, v.color, v.talla, v.sku
                FROM variantes_producto v JOIN productos p ON v.producto_id = p.id WHERE v.id = ?
                """, variantId);
    }

    public List<Map<String, Object>> recipeForCalculation(int variantId) {
        return select("""
                SELECT b.cantidad_requerida, m.id AS material_id, m.codigo,
                       m.nombre AS material, m.unidad_medida, m.stock_disponible
                FROM bom_recetas b JOIN materiales m ON b.material_id = m.id WHERE b.variante_id = ?
                """, variantId);
    }

    public List<Map<String, Object>> materialsWithProviders() {
        return select("""
                SELECT m.*, COALESCE(p.nombre, 'Sin Proveedor') AS proveedor
                FROM materiales m LEFT JOIN proveedores p ON m.proveedor_id = p.id ORDER BY m.id DESC
                """);
    }

    public List<Map<String, Object>> providersByName() {
        return select("SELECT * FROM proveedores ORDER BY nombre");
    }

    public Map<String, Object> materialById(int id) {
        return selectOne("SELECT * FROM materiales WHERE id = ?", id);
    }

    public List<Map<String, Object>> inventoryMovements() {
        return select("""
                SELECT mov.*, m.nombre AS material, u.nombre AS usuario
                FROM movimientos_inventario mov JOIN materiales m ON mov.material_id = m.id
                JOIN usuarios u ON mov.usuario_id = u.id ORDER BY mov.fecha DESC
                """);
    }

    public List<Map<String, Object>> clientsById() {
        return select("SELECT * FROM clientes ORDER BY id DESC");
    }

    public List<Map<String, Object>> providersById() {
        return select("SELECT * FROM proveedores ORDER BY id DESC");
    }

    public Map<String, Object> clientById(int id) {
        return selectOne("SELECT * FROM clientes WHERE id = ?", id);
    }

    public Map<String, Object> providerById(int id) {
        return selectOne("SELECT * FROM proveedores WHERE id = ?", id);
    }

    public Map<String, Object> satelliteById(int id) {
        return selectOne("SELECT * FROM satelites WHERE id = ?", id);
    }

    public List<Map<String, Object>> productsByName() {
        return select("SELECT * FROM productos ORDER BY nombre_modelo");
    }

    public Map<String, Object> productById(int id) {
        return selectOne("SELECT * FROM productos WHERE id = ?", id);
    }

    public List<Map<String, Object>> materialsByName() {
        return select("SELECT * FROM materiales ORDER BY nombre");
    }

    public List<Map<String, Object>> variantsWithStock() {
        return select("""
                SELECT v.*, v.stock_producto_terminado AS stock, p.nombre_modelo
                FROM variantes_producto v JOIN productos p ON v.producto_id = p.id ORDER BY v.id DESC
                """);
    }

    public List<Map<String, Object>> allRecipes() {
        return select("""
                SELECT b.variante_id, b.material_id, b.cantidad_requerida, m.codigo, m.nombre AS material
                FROM bom_recetas b JOIN materiales m ON m.id = b.material_id ORDER BY m.nombre
                """);
    }

    public Map<String, Object> variantForEdit(int id) {
        return selectOne("""
                SELECT v.*, p.nombre_modelo FROM variantes_producto v
                JOIN productos p ON p.id = v.producto_id WHERE v.id = ?
                """, id);
    }

    public List<Map<String, Object>> recipesForEdit(int id) {
        return select("""
                SELECT b.material_id, b.cantidad_requerida, m.codigo, m.nombre AS material
                FROM bom_recetas b JOIN materiales m ON m.id = b.material_id
                WHERE b.variante_id = ? ORDER BY m.nombre
                """, id);
    }

    public List<Map<String, Object>> ordersForRemission() {
        return select("""
                SELECT op.id, op.codigo_op, p.nombre_modelo, op.estado
                FROM ordenes_produccion op JOIN variantes_producto v ON op.variante_id = v.id
                JOIN productos p ON v.producto_id = p.id ORDER BY op.id DESC
                """);
    }

    public List<Map<String, Object>> satellitesByName() {
        return select("SELECT * FROM satelites ORDER BY nombre_taller");
    }

    public Map<String, Object> orderDetails(int orderId) {
        return selectOne("""
                SELECT op.id AS op_id, op.codigo_op, op.cantidad_a_fabricar, op.estado, op.tarifa_pactada,
                       op.fecha_creacion, op.fecha_limite, op.satelite_id, p.nombre_modelo, v.genero, v.color,
                       v.talla, v.sku, s.nombre_taller, s.encargado, s.telefono, s.direccion
                FROM ordenes_produccion op JOIN variantes_producto v ON op.variante_id = v.id
                JOIN productos p ON v.producto_id = p.id LEFT JOIN satelites s ON op.satelite_id = s.id
                WHERE op.id = ?
                """, orderId);
    }

    public Map<String, Object> orderDetailsByCode(String orderCode) {
        return selectOne("""
                SELECT op.id AS op_id, op.codigo_op, op.cantidad_a_fabricar, op.estado, op.tarifa_pactada,
                       op.fecha_creacion, op.fecha_limite, op.satelite_id, p.nombre_modelo, v.genero, v.color,
                       v.talla, v.sku, s.nombre_taller, s.encargado, s.telefono, s.direccion
                FROM ordenes_produccion op JOIN variantes_producto v ON op.variante_id = v.id
                JOIN productos p ON v.producto_id = p.id LEFT JOIN satelites s ON op.satelite_id = s.id
                WHERE op.codigo_op = ?
                """, orderCode);
    }

    public List<Map<String, Object>> remissionMaterials(int orderId) {
        return select("""
                SELECT m.codigo, m.nombre AS material, m.unidad_medida, b.cantidad_requerida AS por_prenda,
                       b.cantidad_requerida * op.cantidad_a_fabricar AS total_entregado
                FROM bom_recetas b JOIN ordenes_produccion op ON op.variante_id = b.variante_id
                JOIN materiales m ON b.material_id = m.id WHERE op.id = ?
                """, orderId);
    }

    public List<Map<String, Object>> clientsByCompany() {
        return select("SELECT * FROM clientes ORDER BY empresa_nombre");
    }

    public List<Map<String, Object>> variantsForDispatch() {
        return select("""
                SELECT v.id, v.sku, v.genero, v.color, v.talla, v.stock_producto_terminado AS stock,
                       p.nombre_modelo FROM variantes_producto v
                JOIN productos p ON p.id = v.producto_id ORDER BY p.nombre_modelo
                """);
    }

    public List<Map<String, Object>> dispatchDetails() {
        return select("""
                SELECT d.id AS despacho_id, d.codigo_despacho, d.fecha_despacho, d.observaciones,
                       c.empresa_nombre, c.contacto, p.nombre_modelo, v.genero, v.color, v.talla, dd.cantidad
                FROM despachos d JOIN clientes c ON d.cliente_id = c.id
                JOIN despacho_detalles dd ON dd.despacho_id = d.id
                JOIN variantes_producto v ON dd.variante_id = v.id
                JOIN productos p ON v.producto_id = p.id ORDER BY d.fecha_despacho DESC
                """);
    }

    public List<Map<String, Object>> dispatchDetailsById(int id) {
        return select("""
                SELECT d.id AS despacho_id, d.codigo_despacho, d.fecha_despacho, d.observaciones,
                       c.id AS cliente_id, c.empresa_nombre, c.contacto, p.nombre_modelo,
                       v.id AS variante_id, v.genero, v.color, v.talla, v.sku, dd.cantidad
                FROM despachos d JOIN clientes c ON d.cliente_id = c.id
                JOIN despacho_detalles dd ON dd.despacho_id = d.id
                JOIN variantes_producto v ON dd.variante_id = v.id
                JOIN productos p ON v.producto_id = p.id WHERE d.id = ? ORDER BY dd.id
                """, id);
    }

    public Map<String, Object> variantStock(int variantId) {
        return selectOne("SELECT stock_producto_terminado FROM variantes_producto WHERE id = ?", variantId);
    }

    public List<Map<String, Object>> usersById() {
        return select("SELECT id, nombre, email, rol, creado_en FROM usuarios ORDER BY id DESC");
    }

    public Map<String, Object> userById(int id) {
        return selectOne("SELECT id, nombre, email, rol FROM usuarios WHERE id = ?", id);
    }

    private int count(String sql) {
        Integer result = jdbc.queryForObject(sql, Integer.class);
        return result == null ? 0 : result;
    }

    private List<Map<String, Object>> select(String sql, Object... args) {
        return jdbc.queryForList(sql, args);
    }

    private Map<String, Object> selectOne(String sql, Object... args) {
        List<Map<String, Object>> rows = select(sql, args);
        return rows.isEmpty() ? null : rows.get(0);
    }
}
