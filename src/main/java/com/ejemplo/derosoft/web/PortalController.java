package com.ejemplo.derosoft.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Controller
public class PortalController {
    private static final List<String> ORDER_STATES =
            List.of("Pendiente", "Asignada", "En Produccion", "Finalizada", "Entregada");
    private static final List<String> MATERIAL_UNITS =
            List.of("metros", "unidades", "rollos", "carretes");
    private static final List<String> GENDERS = List.of("Hombre", "Mujer", "Unisex");
    private static final List<String> SIZES = List.of("XS", "S", "M", "L", "XL", "XXL");
    private static final String DASHBOARD = "redirect:/app?action=dashboard";

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public PortalController(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    @GetMapping("/")
    public String home(HttpSession session) {
        return session.getAttribute("usuario_id") == null
                ? "redirect:/app?action=login" : DASHBOARD;
    }

    @RequestMapping("/app")
    public String index(HttpServletRequest request, HttpSession session, Model model) {
        String action = value(request, "action", "dashboard");
        boolean post = "POST".equalsIgnoreCase(request.getMethod());

        if ("logout".equals(action)) {
            session.invalidate();
            return "redirect:/app?action=login";
        }
        if ("login".equals(action)) {
            return login(request, session, model, post);
        }
        if (session.getAttribute("usuario_id") == null) {
            return "redirect:/app?action=login";
        }
        if (!isAuthorized(action, session)) {
            return "redirect:/app?action=dashboard&error=acceso_denegado";
        }

        model.addAttribute("action", action);
        model.addAttribute("role", session.getAttribute("rol"));
        model.addAttribute("userName", session.getAttribute("nombre_usuario"));
        model.addAttribute("orderStates", ORDER_STATES);
        addFlash(session, model);

        return switch (action) {
            case "", "dashboard" -> dashboard(request, session, model, post);
            case "ordenes", "crear_op" -> createOrder(request, session, model, post);
            case "remision" -> remission(request, model, post);
            case "materiales" -> materials(request, session, model, post);
            case "terceros" -> thirdParties(request, session, model, post);
            case "variantes" -> variants(request, model, post);
            case "despachos" -> dispatches(request, model, post);
            case "usuarios" -> users(request, model, post);
            default -> DASHBOARD;
        };
    }

    private String login(HttpServletRequest request, HttpSession session, Model model, boolean post) {
        if (session.getAttribute("usuario_id") != null) {
            return DASHBOARD;
        }
        String error = "";
        if (post) {
            String email = value(request, "email", "");
            String password = value(request, "password", "");
            List<Map<String, Object>> matches = jdbc.queryForList(
                    "SELECT id, nombre, email, password, rol FROM usuarios WHERE email = ?", email);
            if (!matches.isEmpty() && passwordMatches(password, (String) matches.get(0).get("password"))) {
                Map<String, Object> user = matches.get(0);
                session.setAttribute("usuario_id", user.get("id"));
                session.setAttribute("nombre_usuario", user.get("nombre"));
                session.setAttribute("nombre", user.get("nombre"));
                session.setAttribute("rol", user.get("rol"));
                return DASHBOARD;
            }
            error = "Credenciales incorrectas. Verifique correo y contraseña.";
        }
        model.addAttribute("error", error);
        return "login";
    }

    private boolean passwordMatches(String rawPassword, String storedHash) {
        return LegacyPasswordVerifier.matches(rawPassword, storedHash, passwordEncoder);
    }

    private boolean isAuthorized(String action, HttpSession session) {
        String role = String.valueOf(session.getAttribute("rol"));
        return switch (action) {
            case "materiales", "variantes", "despachos" ->
                    List.of("administrador", "almacen").contains(role);
            case "terceros" -> List.of("administrador", "almacen").contains(role);
            case "usuarios" -> "administrador".equals(role);
            default -> true;
        };
    }

    private String dashboard(HttpServletRequest request, HttpSession session, Model model, boolean post) {
        if (post && request.getParameter("cambiar_estado") != null) {
            int orderId = positiveInt(request, "op_id");
            String state = value(request, "nuevo_estado", "");
            if (orderId > 0 && ORDER_STATES.contains(state)) {
                Boolean changed = transactions.execute(status -> {
                    List<Map<String, Object>> current = jdbc.queryForList(
                            "SELECT estado, variante_id, cantidad_a_fabricar FROM ordenes_produccion WHERE id = ? FOR UPDATE",
                            orderId);
                    if (current.isEmpty()) {
                        return false;
                    }
                    Map<String, Object> row = current.get(0);
                    String previousState = String.valueOf(row.get("estado"));
                    if ("Finalizada".equals(state)
                            && !List.of("Finalizada", "Entregada").contains(previousState)) {
                        jdbc.update("UPDATE variantes_producto SET stock_producto_terminado = stock_producto_terminado + ? WHERE id = ?",
                                row.get("cantidad_a_fabricar"), row.get("variante_id"));
                    }
                    jdbc.update("UPDATE ordenes_produccion SET estado = ? WHERE id = ?", state, orderId);
                    return true;
                });
                flash(session, Boolean.TRUE.equals(changed)
                        ? "El estado de la orden fue actualizado a '" + state + "' con éxito."
                        : "La orden especificada no existe.", Boolean.TRUE.equals(changed) ? "success" : "danger");
                model.addAttribute("message", session.getAttribute("mensaje"));
                model.addAttribute("messageType", session.getAttribute("tipo_mensaje"));
                session.removeAttribute("mensaje");
                session.removeAttribute("tipo_mensaje");
            } else {
                flash(session, "Seleccione un estado válido para una orden existente.", "warning");
            }
            return DASHBOARD;
        }
        model.addAttribute("pendingCount", count("SELECT COUNT(*) FROM ordenes_produccion WHERE estado = 'Pendiente'"));
        model.addAttribute("productionCount", count(
                "SELECT COUNT(*) FROM ordenes_produccion WHERE estado IN ('Asignada', 'En Produccion')"));
        model.addAttribute("finishedCount", count("SELECT COUNT(*) FROM ordenes_produccion WHERE estado = 'Finalizada'"));
        model.addAttribute("lowStockCount", count("SELECT COUNT(*) FROM materiales WHERE stock_disponible <= stock_minimo"));
        model.addAttribute("orders", jdbc.queryForList("""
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
                """));
        return "dashboard";
    }

    private String createOrder(HttpServletRequest request, HttpSession session, Model model, boolean post) {
        List<Map<String, Object>> variants = jdbc.queryForList("""
                SELECT v.id, p.nombre_modelo, v.genero, v.color, v.talla, v.sku
                FROM variantes_producto v JOIN productos p ON v.producto_id = p.id
                ORDER BY p.nombre_modelo ASC
                """);
        model.addAttribute("variants", variants);
        model.addAttribute("orderStates", ORDER_STATES);
        int variantId = positiveInt(request, "variante_id");
        int quantity = positiveInt(request, "cantidad");

        if (post && request.getParameter("confirmar_crear_op") != null) {
            variantId = positiveInt(request, "variante_id_confirm");
            quantity = positiveInt(request, "cantidad_confirm");
            if (variantId <= 0 || quantity <= 0) {
                model.addAttribute("message", "Seleccione una variante y una cantidad válida mayor a cero.");
                model.addAttribute("messageType", "warning");
            } else {
                String code = "OP-" + UUID.randomUUID().toString().replace("-", "")
                        .substring(0, 10).toUpperCase(Locale.ROOT);
                int userId = sessionInteger(session, "usuario_id");
                int confirmedVariantId = variantId;
                int confirmedQuantity = quantity;
                Boolean created = transactions.execute(status -> {
                    List<Map<String, Object>> recipe = jdbc.queryForList("""
                            SELECT b.cantidad_requerida, m.id AS material_id, m.nombre AS material,
                                   m.unidad_medida, m.stock_disponible
                            FROM bom_recetas b JOIN materiales m ON b.material_id = m.id
                            WHERE b.variante_id = ? FOR UPDATE
                            """, confirmedVariantId);
                    if (recipe.isEmpty() || !hasStock(recipe, confirmedQuantity)) {
                        return false;
                    }
                    jdbc.update("""
                            INSERT INTO ordenes_produccion
                                (codigo_op, variante_id, cantidad_a_fabricar, estado)
                            VALUES (?, ?, ?, 'Pendiente')
                            """, code, confirmedVariantId, confirmedQuantity);
                    for (Map<String, Object> item : recipe) {
                        BigDecimal oldStock = decimal(item.get("stock_disponible"));
                        BigDecimal needed = decimal(item.get("cantidad_requerida"))
                                .multiply(BigDecimal.valueOf(confirmedQuantity));
                        int updated = jdbc.update("""
                                UPDATE materiales SET stock_disponible = stock_disponible - ?
                                WHERE id = ? AND stock_disponible >= ?
                                """, needed, item.get("material_id"), needed);
                        if (updated != 1) {
                            status.setRollbackOnly();
                            return false;
                        }
                        BigDecimal newStock = oldStock.subtract(needed);
                        jdbc.update("""
                                INSERT INTO movimientos_inventario
                                    (material_id, usuario_id, tipo_movimiento, cantidad,
                                     stock_anterior, stock_nuevo, observacion)
                                VALUES (?, ?, 'Salida Produccion', ?, ?, ?, ?)
                                """, item.get("material_id"), userId, needed, oldStock, newStock,
                                "Descuento automático por creación de " + code);
                    }
                    return true;
                });
                if (Boolean.TRUE.equals(created)) {
                    model.addAttribute("message", "¡Orden de Producción " + code
                            + " creada exitosamente y los materiales han sido descontados del inventario!");
                    model.addAttribute("messageType", "success");
                    variantId = 0;
                    quantity = 0;
                } else {
                    model.addAttribute("message",
                            "No fue posible crear la orden: el BOM no existe o el stock de insumos cambió durante el proceso.");
                    model.addAttribute("messageType", "danger");
                }
            }
        }

        model.addAttribute("selectedVariant", variantId);
        model.addAttribute("selectedQuantity", quantity);
        if (post && (request.getParameter("calcular_insumos") != null
                || request.getParameter("calcular_maximo") != null)) {
            calculateOrder(request, model, variantId, quantity);
        }
        return "orders";
    }

    private void calculateOrder(HttpServletRequest request, Model model, int variantId, int quantity) {
        if (variantId <= 0) {
            model.addAttribute("message", "Por favor seleccione una variante de la lista.");
            model.addAttribute("messageType", "warning");
            return;
        }
        List<Map<String, Object>> selected = jdbc.queryForList("""
                SELECT v.id, p.nombre_modelo, v.genero, v.color, v.talla, v.sku
                FROM variantes_producto v JOIN productos p ON v.producto_id = p.id WHERE v.id = ?
                """, variantId);
        if (selected.isEmpty()) {
            model.addAttribute("message", "La variante seleccionada no existe.");
            model.addAttribute("messageType", "warning");
            return;
        }
        List<Map<String, Object>> recipe = jdbc.queryForList("""
                SELECT b.cantidad_requerida, m.id AS material_id, m.codigo,
                       m.nombre AS material, m.unidad_medida, m.stock_disponible
                FROM bom_recetas b JOIN materiales m ON b.material_id = m.id WHERE b.variante_id = ?
                """, variantId);
        model.addAttribute("variantInfo", selected.get(0));
        if (recipe.isEmpty()) {
            model.addAttribute("message", "La variante seleccionada no tiene una lista de materiales (BOM) registrada.");
            model.addAttribute("messageType", "warning");
            return;
        }

        int maximum = Integer.MAX_VALUE;
        String bottleneck = "";
        boolean enough = true;
        for (Map<String, Object> item : recipe) {
            BigDecimal consumption = decimal(item.get("cantidad_requerida"));
            BigDecimal stock = decimal(item.get("stock_disponible"));
            int possible = consumption.signum() > 0
                    ? stock.divide(consumption, 0, RoundingMode.FLOOR).intValue() : Integer.MAX_VALUE;
            if (possible < maximum) {
                maximum = possible;
                bottleneck = item.get("material") + " (Disponible: " + stock.setScale(2, RoundingMode.HALF_UP)
                        + " " + item.get("unidad_medida") + ")";
            }
            BigDecimal required = consumption.multiply(BigDecimal.valueOf(
                    request.getParameter("calcular_maximo") != null ? Math.max(maximum, 0) : quantity));
            item.put("total_requerido", required);
            item.put("suficiente", stock.compareTo(required) >= 0);
            if (stock.compareTo(required) < 0) {
                enough = false;
            }
        }
        maximum = maximum == Integer.MAX_VALUE ? 0 : maximum;
        if (request.getParameter("calcular_maximo") != null) {
            quantity = maximum;
            enough = true;
            for (Map<String, Object> item : recipe) {
                BigDecimal required = decimal(item.get("cantidad_requerida")).multiply(BigDecimal.valueOf(quantity));
                item.put("total_requerido", required);
                item.put("suficiente", decimal(item.get("stock_disponible")).compareTo(required) >= 0);
            }
        } else if (quantity <= 0) {
            model.addAttribute("message",
                    "Ingrese una cantidad a fabricar válida mayor a cero o use el botón de Máximo Fabricable.");
            model.addAttribute("messageType", "warning");
        }
        model.addAttribute("selectedQuantity", quantity);
        model.addAttribute("bom", recipe);
        model.addAttribute("maximum", maximum);
        model.addAttribute("bottleneck", bottleneck);
        model.addAttribute("canCreate", enough && quantity > 0);
    }

    private boolean hasStock(List<Map<String, Object>> recipe, int quantity) {
        return recipe.stream().allMatch(item -> decimal(item.get("stock_disponible")).compareTo(
                decimal(item.get("cantidad_requerida")).multiply(BigDecimal.valueOf(quantity))) >= 0);
    }

    private String materials(HttpServletRequest request, HttpSession session, Model model, boolean post) {
        if (post) {
            materialAction(request, session);
            return "redirect:/app?action=materiales";
        }
        model.addAttribute("materials", jdbc.queryForList("""
                SELECT m.*, COALESCE(p.nombre, 'Sin Proveedor') AS proveedor
                FROM materiales m LEFT JOIN proveedores p ON m.proveedor_id = p.id ORDER BY m.id DESC
                """));
        model.addAttribute("providers", jdbc.queryForList("SELECT * FROM proveedores ORDER BY nombre"));
        int editId = positiveInt(request, "edit_id");
        model.addAttribute("editingMaterial", editId > 0 ? oneOrNull(
                "SELECT * FROM materiales WHERE id = ?", editId) : null);
        model.addAttribute("movements", jdbc.queryForList("""
                SELECT mov.*, m.nombre AS material, u.nombre AS usuario
                FROM movimientos_inventario mov JOIN materiales m ON mov.material_id = m.id
                JOIN usuarios u ON mov.usuario_id = u.id ORDER BY mov.fecha DESC
                """));
        model.addAttribute("materialUnits", MATERIAL_UNITS);
        return "materials";
    }

    private void materialAction(HttpServletRequest request, HttpSession session) {
        int userId = sessionInteger(session, "usuario_id");
        if (request.getParameter("guardar_material") != null) {
            String code = value(request, "codigo", "");
            String name = value(request, "nombre", "");
            String unit = value(request, "unidad_medida", "");
            BigDecimal stock = decimal(value(request, "stock_disponible", "0"));
            BigDecimal minimum = decimal(value(request, "stock_minimo", "0"));
            Integer provider = optionalInt(request, "proveedor_id");
            if (code.isBlank() || name.isBlank() || !MATERIAL_UNITS.contains(unit)
                    || stock.signum() < 0 || minimum.signum() < 0) {
                flash(session, "Completa los datos del material con valores válidos.", "warning");
                return;
            }
            transactions.executeWithoutResult(status -> {
                KeyHolder key = new GeneratedKeyHolder();
                jdbc.update(connection -> {
                    var statement = connection.prepareStatement("""
                            INSERT INTO materiales (codigo, nombre, unidad_medida, stock_disponible,
                                                    stock_minimo, proveedor_id)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setString(1, code);
                    statement.setString(2, name);
                    statement.setString(3, unit);
                    statement.setBigDecimal(4, stock);
                    statement.setBigDecimal(5, minimum);
                    if (provider == null) statement.setNull(6, java.sql.Types.INTEGER);
                    else statement.setInt(6, provider);
                    return statement;
                }, key);
                Number materialId = key.getKey();
                if (materialId != null && stock.signum() > 0) {
                    jdbc.update("""
                            INSERT INTO movimientos_inventario
                                (material_id, usuario_id, tipo_movimiento, cantidad,
                                 stock_anterior, stock_nuevo, observacion)
                            VALUES (?, ?, 'Entrada Pedido', ?, 0, ?, 'Ingreso e inventario inicial')
                            """, materialId.intValue(), userId, stock, stock);
                }
            });
            flash(session, "Material registrado correctamente.", "success");
        } else if (request.getParameter("editar_material") != null) {
            int id = positiveInt(request, "id");
            String code = value(request, "codigo", "");
            String name = value(request, "nombre", "");
            String unit = value(request, "unidad_medida", "");
            BigDecimal stock = decimal(value(request, "stock_disponible", "0"));
            BigDecimal minimum = decimal(value(request, "stock_minimo", "0"));
            Integer provider = optionalInt(request, "proveedor_id");
            if (id <= 0 || code.isBlank() || name.isBlank() || !MATERIAL_UNITS.contains(unit)
                    || stock.signum() < 0 || minimum.signum() < 0) {
                flash(session, "Completa los datos del material con valores válidos.", "warning");
                return;
            }
            transactions.executeWithoutResult(status -> {
                Map<String, Object> old = jdbc.queryForMap(
                        "SELECT stock_disponible FROM materiales WHERE id = ? FOR UPDATE", id);
                BigDecimal previous = decimal(old.get("stock_disponible"));
                jdbc.update("""
                        UPDATE materiales SET codigo = ?, nombre = ?, unidad_medida = ?, stock_disponible = ?,
                                              stock_minimo = ?, proveedor_id = ? WHERE id = ?
                        """, code, name, unit, stock, minimum, provider, id);
                if (previous.compareTo(stock) != 0) {
                    String movementType = stock.compareTo(previous) > 0 ? "Entrada Pedido" : "Ajuste Manual";
                    jdbc.update("""
                            INSERT INTO movimientos_inventario
                                (material_id, usuario_id, tipo_movimiento, cantidad,
                                 stock_anterior, stock_nuevo, observacion)
                            VALUES (?, ?, ?, ?, ?, ?, ?)
                            """, id, userId, movementType, stock.subtract(previous).abs(), previous, stock,
                            value(request, "observacion_ajuste", "Ajuste de datos"));
                }
            });
            flash(session, "Material actualizado correctamente.", "success");
        } else if (request.getParameter("eliminar_material") != null) {
            int id = positiveInt(request, "id");
            if (id <= 0) {
                flash(session, "Seleccione un material válido.", "warning");
                return;
            }
            try {
                jdbc.update("DELETE FROM materiales WHERE id = ?", id);
                flash(session, "Insumo eliminado correctamente.", "success");
            } catch (DataIntegrityViolationException ex) {
                flash(session, "No se puede eliminar (en uso).", "danger");
            }
        }
    }

    private String thirdParties(HttpServletRequest request, HttpSession session, Model model, boolean post) {
        if (post) {
            thirdPartyAction(request, session);
            String tab = "proveedores".equals(value(request, "tab_activa", "clientes"))
                    ? "proveedores" : "clientes";
            return "redirect:/app?action=terceros&tab=" + tab;
        }
        model.addAttribute("clients", jdbc.queryForList("SELECT * FROM clientes ORDER BY id DESC"));
        model.addAttribute("providers", jdbc.queryForList("SELECT * FROM proveedores ORDER BY id DESC"));
        String kind = value(request, "kind", "");
        String tab = "proveedores".equals(value(request, "tab", "clientes")) || "provider".equals(kind)
                ? "proveedores" : "clientes";
        int editId = positiveInt(request, "edit_id");
        model.addAttribute("editingClient", editId > 0 && "client".equals(value(request, "kind", ""))
                ? oneOrNull("SELECT * FROM clientes WHERE id = ?", editId) : null);
        model.addAttribute("editingProvider", editId > 0 && "provider".equals(kind)
                ? oneOrNull("SELECT * FROM proveedores WHERE id = ?", editId) : null);
        model.addAttribute("activeTab", tab);
        return "third-parties";
    }

    private void thirdPartyAction(HttpServletRequest request, HttpSession session) {
        String action = value(request, "accion", "");
        int id = positiveInt(request, "id");
        String tab = "proveedores".equals(value(request, "tab_activa", "clientes"))
                ? "proveedores" : "clientes";
        try {
            switch (action) {
                case "crear_cliente" -> {
                    String company = value(request, "empresa_nombre", "");
                    if (company.isBlank()) {
                        flash(session, "El nombre del cliente es obligatorio.", "warning");
                    } else {
                        jdbc.update("INSERT INTO clientes (empresa_nombre, contacto, telefono, direccion) VALUES (?, ?, ?, ?)",
                                company, value(request, "contacto", ""), value(request, "telefono", ""),
                                value(request, "direccion", ""));
                        flash(session, "Cliente guardado exitosamente.", "success");
                    }
                }
                case "editar_cliente" -> {
                    jdbc.update("UPDATE clientes SET empresa_nombre = ?, contacto = ?, telefono = ?, direccion = ? WHERE id = ?",
                            value(request, "empresa_nombre", ""), value(request, "contacto", ""),
                            value(request, "telefono", ""), value(request, "direccion", ""), id);
                    flash(session, "Cliente actualizado exitosamente.", "success");
                }
                case "eliminar_cliente" -> {
                    jdbc.update("DELETE FROM clientes WHERE id = ?", id);
                    flash(session, "Cliente eliminado correctamente.", "warning");
                }
                case "crear_proveedor" -> {
                    String name = value(request, "nombre", "");
                    if (name.isBlank()) {
                        flash(session, "El nombre del proveedor es obligatorio.", "warning");
                    } else {
                        jdbc.update("INSERT INTO proveedores (nombre, contacto, telefono, email) VALUES (?, ?, ?, ?)",
                                name, value(request, "contacto", ""), value(request, "telefono", ""),
                                value(request, "email", ""));
                        flash(session, "Proveedor guardado exitosamente.", "success");
                    }
                }
                case "editar_proveedor" -> {
                    jdbc.update("UPDATE proveedores SET nombre = ?, contacto = ?, telefono = ?, email = ? WHERE id = ?",
                            value(request, "nombre", ""), value(request, "contacto", ""),
                            value(request, "telefono", ""), value(request, "email", ""), id);
                    flash(session, "Proveedor actualizado exitosamente.", "success");
                }
                case "eliminar_proveedor" -> {
                    jdbc.update("DELETE FROM proveedores WHERE id = ?", id);
                    flash(session, "Proveedor eliminado correctamente.", "warning");
                }
                default -> flash(session, "Acción no válida.", "warning");
            }
        } catch (DataIntegrityViolationException ex) {
            String message = action.endsWith("cliente")
                    ? "No se puede eliminar el cliente porque está asociado a despachos."
                    : "No se puede eliminar el proveedor porque tiene materiales vinculados.";
            flash(session, message, "danger");
        }
    }

    private String variants(HttpServletRequest request, Model model, boolean post) {
        if (post) {
            variantAction(request, model);
            return "redirect:/app?action=variantes";
        }
        model.addAttribute("products", jdbc.queryForList("SELECT * FROM productos ORDER BY nombre_modelo"));
        model.addAttribute("materials", jdbc.queryForList("SELECT * FROM materiales ORDER BY nombre"));
        model.addAttribute("variants", jdbc.queryForList("""
                SELECT v.*, v.stock_producto_terminado AS stock, p.nombre_modelo
                FROM variantes_producto v JOIN productos p ON v.producto_id = p.id ORDER BY v.id DESC
                """));
        model.addAttribute("recipes", jdbc.queryForList("""
                SELECT b.variante_id, b.material_id, b.cantidad_requerida, m.codigo, m.nombre AS material
                FROM bom_recetas b JOIN materiales m ON m.id = b.material_id ORDER BY m.nombre
                """));
        int editId = positiveInt(request, "edit_id");
        model.addAttribute("editingVariant", editId > 0 ? oneOrNull("""
                SELECT v.*, p.nombre_modelo FROM variantes_producto v
                JOIN productos p ON p.id = v.producto_id WHERE v.id = ?
                """, editId) : null);
        model.addAttribute("editingRecipe", editId > 0 ? jdbc.queryForList("""
                SELECT b.material_id, b.cantidad_requerida, m.codigo, m.nombre AS material
                FROM bom_recetas b JOIN materiales m ON m.id = b.material_id
                WHERE b.variante_id = ? ORDER BY m.nombre
                """, editId) : List.of());
        model.addAttribute("genders", GENDERS);
        model.addAttribute("sizes", SIZES);
        return "variants";
    }

    private void variantAction(HttpServletRequest request, Model model) {
        String button = firstPresent(request, "crear_modelo", "crear_variante_bom", "editar_variante_bom", "eliminar_variante");
        try {
            switch (button) {
                case "crear_modelo" -> {
                    String name = value(request, "nombre_modelo", "");
                    if (name.isBlank()) {
                        flash(request.getSession(), "El nombre del modelo es obligatorio.", "warning");
                    } else {
                        jdbc.update("INSERT INTO productos (nombre_modelo, descripcion) VALUES (?, ?)",
                                name, value(request, "descripcion", ""));
                        flash(request.getSession(), "Modelo creado con éxito.", "success");
                    }
                }
                case "crear_variante_bom", "editar_variante_bom" -> saveVariant(request, button);
                case "eliminar_variante" -> {
                    int id = positiveInt(request, "id");
                    jdbc.update("DELETE FROM variantes_producto WHERE id = ?", id);
                    flash(request.getSession(), "Variante eliminada.", "success");
                }
                default -> flash(request.getSession(), "Acción no válida.", "warning");
            }
        } catch (DataIntegrityViolationException ex) {
            String message = "eliminar_variante".equals(button)
                    ? "No se puede eliminar (asociada a órdenes)."
                    : "No fue posible guardar la variante; revisa el SKU, los valores y los materiales.";
            flash(request.getSession(), message, "danger");
        }
    }

    private void saveVariant(HttpServletRequest request, String button) {
        int id = positiveInt(request, "id");
        int productId = positiveInt(request, "producto_id");
        String sku = value(request, "sku", "");
        String gender = value(request, "genero", "");
        String color = value(request, "color", "");
        String size = value(request, "talla", "");
        String[] materialNames = request.getParameterValues("editar_variante_bom".equals(button)
                ? "material_id_edit" : "material_id");
        String[] quantityNames = request.getParameterValues("editar_variante_bom".equals(button)
                ? "cantidad_requerida_edit" : "cantidad_requerida");
        List<Integer> materials = new ArrayList<>();
        List<BigDecimal> quantities = new ArrayList<>();
        if (materialNames != null && quantityNames != null) {
            for (int i = 0; i < Math.min(materialNames.length, quantityNames.length); i++) {
                int materialId = parsePositiveInt(materialNames[i]);
                BigDecimal amount = decimal(quantityNames[i]);
                if (materialId > 0 && amount.signum() > 0) {
                    materials.add(materialId);
                    quantities.add(amount);
                }
            }
        }
        if (productId <= 0 || sku.isBlank() || color.isBlank()
                || !GENDERS.contains(gender) || !SIZES.contains(size)
                || ("editar_variante_bom".equals(button) && id <= 0)) {
            flash(request.getSession(), "Completa los datos de la variante con valores válidos.", "warning");
            return;
        }
        int existingId = id;
        transactions.executeWithoutResult(status -> {
            int variantId = existingId;
            if ("editar_variante_bom".equals(button)) {
                jdbc.update("""
                        UPDATE variantes_producto SET producto_id = ?, sku = ?, genero = ?, color = ?, talla = ?
                        WHERE id = ?
                        """, productId, sku, gender, color, size, variantId);
                jdbc.update("DELETE FROM bom_recetas WHERE variante_id = ?", variantId);
            } else {
                jdbc.update("""
                        INSERT INTO variantes_producto
                            (producto_id, sku, genero, color, talla, stock_producto_terminado)
                        VALUES (?, ?, ?, ?, ?, 0)
                        """, productId, sku, gender, color, size);
                variantId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
            }
            for (int i = 0; i < materials.size(); i++) {
                jdbc.update("INSERT INTO bom_recetas (variante_id, material_id, cantidad_requerida) VALUES (?, ?, ?)",
                        variantId, materials.get(i), quantities.get(i));
            }
        });
        flash(request.getSession(), "editar_variante_bom".equals(button)
                ? "Variante y receta actualizadas." : "Variante y receta BOM creadas.", "success");
    }

    private String remission(HttpServletRequest request, Model model, boolean post) {
        int orderId = positiveInt(request, "id");
        if (post && request.getParameter("asignar_satelite") != null) {
            orderId = positiveInt(request, "op_id");
            Integer satelliteId = optionalInt(request, "satelite_id");
            BigDecimal rate = decimal(value(request, "tarifa_pactada", "0"));
            String deadline = value(request, "fecha_limite", "");
            if (orderId <= 0 || satelliteId == null || deadline.isBlank()) {
                model.addAttribute("message", "Seleccione un taller y una fecha límite válidos.");
                model.addAttribute("messageType", "warning");
            } else {
                jdbc.update("""
                        UPDATE ordenes_produccion
                        SET satelite_id = ?, tarifa_pactada = ?, fecha_limite = ?,
                            estado = IF(estado = 'Pendiente', 'Asignada', estado)
                        WHERE id = ?
                        """, satelliteId, rate, deadline, orderId);
                model.addAttribute("message", "Asignación de taller actualizada correctamente.");
                model.addAttribute("messageType", "success");
            }
        }
        model.addAttribute("orders", jdbc.queryForList("""
                SELECT op.id, op.codigo_op, p.nombre_modelo, op.estado
                FROM ordenes_produccion op JOIN variantes_producto v ON op.variante_id = v.id
                JOIN productos p ON v.producto_id = p.id ORDER BY op.id DESC
                """));
        model.addAttribute("satellites", jdbc.queryForList("SELECT * FROM satelites ORDER BY nombre_taller"));
        model.addAttribute("orderDetail", orderId > 0 ? oneOrNull("""
                SELECT op.id AS op_id, op.codigo_op, op.cantidad_a_fabricar, op.estado, op.tarifa_pactada,
                       op.fecha_creacion, op.fecha_limite, op.satelite_id, p.nombre_modelo, v.genero, v.color,
                       v.talla, v.sku, s.nombre_taller, s.encargado, s.telefono, s.direccion
                FROM ordenes_produccion op JOIN variantes_producto v ON op.variante_id = v.id
                JOIN productos p ON v.producto_id = p.id LEFT JOIN satelites s ON op.satelite_id = s.id
                WHERE op.id = ?
                """, orderId) : null);
        model.addAttribute("remissionMaterials", orderId > 0 ? jdbc.queryForList("""
                SELECT m.codigo, m.nombre AS material, m.unidad_medida, b.cantidad_requerida AS por_prenda,
                       b.cantidad_requerida * op.cantidad_a_fabricar AS total_entregado
                FROM bom_recetas b JOIN ordenes_produccion op ON op.variante_id = b.variante_id
                JOIN materiales m ON b.material_id = m.id WHERE op.id = ?
                """, orderId) : List.of());
        model.addAttribute("selectedOrder", orderId);
        return "remission";
    }

    private String dispatches(HttpServletRequest request, Model model, boolean post) {
        if (post) {
            dispatchAction(request, model);
            return "redirect:/app?action=despachos";
        }
        model.addAttribute("clients", jdbc.queryForList("SELECT * FROM clientes ORDER BY empresa_nombre"));
        model.addAttribute("variants", jdbc.queryForList("""
                SELECT v.id, v.sku, v.genero, v.color, v.talla, v.stock_producto_terminado AS stock,
                       p.nombre_modelo FROM variantes_producto v
                JOIN productos p ON p.id = v.producto_id ORDER BY p.nombre_modelo
                """));
        model.addAttribute("dispatches", jdbc.queryForList("""
                SELECT d.id AS despacho_id, d.codigo_despacho, d.fecha_despacho, d.observaciones,
                       c.empresa_nombre, c.contacto, p.nombre_modelo, v.genero, v.color, v.talla, dd.cantidad
                FROM despachos d JOIN clientes c ON d.cliente_id = c.id
                JOIN despacho_detalles dd ON dd.despacho_id = d.id
                JOIN variantes_producto v ON dd.variante_id = v.id
                JOIN productos p ON v.producto_id = p.id ORDER BY d.fecha_despacho DESC
                """));
        return "dispatches";
    }

    private void dispatchAction(HttpServletRequest request, Model model) {
        if (request.getParameter("registrar_despacho") != null) {
            int clientId = positiveInt(request, "cliente_id");
            int variantId = positiveInt(request, "variante_id");
            int quantity = positiveInt(request, "cantidad");
            if (clientId <= 0 || variantId <= 0 || quantity <= 0) {
                flash(request.getSession(), "Seleccione cliente, variante y cantidad válidos.", "warning");
                return;
            }
            String code = "DESP-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
            Boolean created = transactions.execute(status -> {
                List<Map<String, Object>> stockRows = jdbc.queryForList(
                        "SELECT stock_producto_terminado FROM variantes_producto WHERE id = ? FOR UPDATE",
                        variantId);
                if (stockRows.isEmpty()
                        || ((Number) stockRows.get(0).get("stock_producto_terminado")).intValue() < quantity) {
                    return false;
                }
                jdbc.update("INSERT INTO despachos (codigo_despacho, cliente_id, observaciones) VALUES (?, ?, ?)",
                        code, clientId, value(request, "observaciones", ""));
                Integer dispatchId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
                jdbc.update("INSERT INTO despacho_detalles (despacho_id, variante_id, cantidad) VALUES (?, ?, ?)",
                        dispatchId, variantId, quantity);
                int updated = jdbc.update("""
                        UPDATE variantes_producto SET stock_producto_terminado = stock_producto_terminado - ?
                        WHERE id = ? AND stock_producto_terminado >= ?
                        """, quantity, variantId, quantity);
                if (updated != 1) {
                    status.setRollbackOnly();
                    return false;
                }
                return true;
            });
            if (Boolean.TRUE.equals(created)) {
                flash(request.getSession(), "Despacho " + code + " registrado con éxito.", "success");
            } else {
                Object stock = oneOrNull(
                        "SELECT stock_producto_terminado FROM variantes_producto WHERE id = ?", variantId);
                String available = stock == null ? "0" : String.valueOf(((Map<?, ?>) stock).get("stock_producto_terminado"));
                flash(request.getSession(), "Stock insuficiente (Disponible: " + available + " und)", "danger");
            }
        } else if (request.getParameter("anular_despacho") != null) {
            int dispatchId = positiveInt(request, "despacho_id");
            Boolean annulled = transactions.execute(status -> {
                List<Map<String, Object>> details = jdbc.queryForList(
                        "SELECT variante_id, cantidad FROM despacho_detalles WHERE despacho_id = ? FOR UPDATE",
                        dispatchId);
                if (details.isEmpty()) {
                    return false;
                }
                for (Map<String, Object> item : details) {
                    jdbc.update("UPDATE variantes_producto SET stock_producto_terminado = stock_producto_terminado + ? WHERE id = ?",
                            item.get("cantidad"), item.get("variante_id"));
                }
                jdbc.update("DELETE FROM despachos WHERE id = ?", dispatchId);
                return true;
            });
            flash(request.getSession(), Boolean.TRUE.equals(annulled)
                    ? "Despacho anulado y stock reingresado." : "Error al anular despacho.",
                    Boolean.TRUE.equals(annulled) ? "success" : "danger");
        }
    }

    private String users(HttpServletRequest request, Model model, boolean post) {
        if (post) {
            userAction(request);
            return "redirect:/app?action=usuarios";
        }
        model.addAttribute("users", jdbc.queryForList(
                "SELECT id, nombre, email, rol, creado_en FROM usuarios ORDER BY id DESC"));
        int editId = positiveInt(request, "edit_id");
        model.addAttribute("editingUser", editId > 0 ? oneOrNull(
                "SELECT id, nombre, email, rol FROM usuarios WHERE id = ?", editId) : null);
        return "users";
    }

    private void userAction(HttpServletRequest request) {
        HttpSession session = request.getSession();
        String action = value(request, "accion", "");
        int id = positiveInt(request, "id");
        String name = value(request, "nombre", "");
        String email = value(request, "email", "");
        String role = value(request, "rol", "almacen");
        String password = value(request, "password", "");
        if (!List.of("administrador", "almacen", "satelite").contains(role)) {
            flash(session, "Selecciona un rol válido.", "warning");
            return;
        }
        try {
            switch (action) {
                case "crear" -> {
                    if (name.isBlank() || email.isBlank() || password.isBlank()) {
                        flash(session, "Completa todos los campos obligatorios.", "danger");
                        return;
                    }
                    jdbc.update("INSERT INTO usuarios (nombre, email, password, rol) VALUES (?, ?, ?, ?)",
                            name, email, passwordEncoder.encode(password), role);
                    flash(session, "Usuario creado correctamente.", "success");
                }
                case "editar" -> {
                    if (id <= 0 || name.isBlank() || email.isBlank()) {
                        flash(session, "Completa todos los campos obligatorios.", "danger");
                        return;
                    }
                    jdbc.update("UPDATE usuarios SET nombre = ?, email = ?, rol = ? WHERE id = ?",
                            name, email, role, id);
                    if (!password.isBlank()) {
                        jdbc.update("UPDATE usuarios SET password = ? WHERE id = ?",
                                passwordEncoder.encode(password), id);
                    }
                    flash(session, "Usuario actualizado correctamente.", "success");
                }
                case "eliminar" -> {
                    if (id > 0 && id != sessionInteger(session, "usuario_id")) {
                        jdbc.update("DELETE FROM usuarios WHERE id = ?", id);
                        flash(session, "Usuario eliminado correctamente.", "warning");
                    } else {
                        flash(session, "No puedes eliminar el usuario de la sesión actual.", "warning");
                    }
                }
                default -> flash(session, "Acción no válida.", "warning");
            }
        } catch (DataIntegrityViolationException ex) {
            flash(session, "crear".equals(action)
                    ? "El correo electrónico ya está registrado."
                    : "Error al actualizar el usuario.", "danger");
        }
    }

    private void addFlash(HttpSession session, Model model) {
        Object message = session.getAttribute("mensaje");
        if (message != null) {
            model.addAttribute("message", message);
            model.addAttribute("messageType", session.getAttribute("tipo_mensaje"));
            session.removeAttribute("mensaje");
            session.removeAttribute("tipo_mensaje");
        }
    }

    private void flash(HttpSession session, String message, String type) {
        session.setAttribute("mensaje", message);
        session.setAttribute("tipo_mensaje", type);
    }

    private int count(String sql) {
        Integer result = jdbc.queryForObject(sql, Integer.class);
        return result == null ? 0 : result;
    }

    private Map<String, Object> oneOrNull(String sql, Object... args) {
        List<Map<String, Object>> rows = jdbc.queryForList(sql, args);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static String value(HttpServletRequest request, String name, String fallback) {
        String parameter = request.getParameter(name);
        return parameter == null ? fallback : parameter.trim();
    }

    private static int positiveInt(HttpServletRequest request, String name) {
        return parsePositiveInt(request.getParameter(name));
    }

    private static int parsePositiveInt(String raw) {
        try {
            int value = Integer.parseInt(raw == null ? "" : raw.trim());
            return value > 0 ? value : 0;
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static Integer optionalInt(HttpServletRequest request, String name) {
        int value = positiveInt(request, name);
        return value == 0 ? null : value;
    }

    private static int sessionInteger(HttpSession session, String name) {
        Object value = session.getAttribute(name);
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static BigDecimal decimal(Object value) {
        try {
            return new BigDecimal(value == null ? "0" : value.toString().trim());
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    private static String firstPresent(HttpServletRequest request, String... names) {
        for (String name : names) {
            if (request.getParameter(name) != null) {
                return name;
            }
        }
        return "";
    }
}
