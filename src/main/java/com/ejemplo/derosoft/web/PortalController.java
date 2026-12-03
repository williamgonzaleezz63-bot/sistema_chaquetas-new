package com.ejemplo.derosoft.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import com.ejemplo.derosoft.service.BusinessDirectoryService;
import com.ejemplo.derosoft.service.InventoryService;
import com.ejemplo.derosoft.service.OrderPlanningService;
import com.ejemplo.derosoft.service.PortalViewService;
import com.ejemplo.derosoft.service.ProductCatalogService;
import com.ejemplo.derosoft.service.ProductionService;
import com.ejemplo.derosoft.service.UserManagementService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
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

    private final PortalViewService views;
    private final InventoryService inventory;
    private final OrderPlanningService orderPlanning;
    private final BusinessDirectoryService directory;
    private final ProductCatalogService productCatalog;
    private final ProductionService production;
    private final UserManagementService userManagement;

    public PortalController(PortalViewService views, InventoryService inventory, OrderPlanningService orderPlanning,
                            BusinessDirectoryService directory, ProductCatalogService productCatalog, ProductionService production,
                            UserManagementService userManagement) {
        this.views = views;
        this.inventory = inventory;
        this.orderPlanning = orderPlanning;
        this.directory = directory;
        this.productCatalog = productCatalog;
        this.production = production;
        this.userManagement = userManagement;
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

        if ("login".equals(action)) {
            return login(request, model);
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

    private String login(HttpServletRequest request, Model model) {
        model.addAttribute("error", request.getParameter("error") == null
                ? "" : "Credenciales incorrectas. Verifique correo y contraseña.");
        return "login";
    }

    private String dashboard(HttpServletRequest request, HttpSession session, Model model, boolean post) {
        if (post && request.getParameter("cancelar_op") != null) {
            if (!isAdministrator()) {
                flash(session, "No tienes permiso para cancelar órdenes de producción.", "danger");
            } else {
                try {
                    boolean cancelled = production.cancelOrder(
                            positiveInt(request, "op_id"), sessionInteger(session, "usuario_id"));
                    flash(session, cancelled
                                    ? "La OP fue eliminada y los materiales regresaron al inventario."
                                    : "Solo se pueden eliminar órdenes que estén en estado Pendiente.",
                            cancelled ? "success" : "warning");
                } catch (IllegalArgumentException | IllegalStateException ex) {
                    flash(session, ex.getMessage(), "danger");
                }
            }
            return DASHBOARD;
        }
        if (post && request.getParameter("cambiar_estado") != null) {
            int orderId = positiveInt(request, "op_id");
            String state = value(request, "nuevo_estado", "");
            if (orderId > 0 && ORDER_STATES.contains(state)) {
                boolean changed = production.changeOrderState(orderId, state);
                flash(session, changed
                        ? "El estado de la orden fue actualizado a '" + state + "' con éxito."
                        : "La orden no existe o no se puede reabrir después de finalizarla.",
                        changed ? "success" : "danger");
                model.addAttribute("message", session.getAttribute("mensaje"));
                model.addAttribute("messageType", session.getAttribute("tipo_mensaje"));
                session.removeAttribute("mensaje");
                session.removeAttribute("tipo_mensaje");
            } else {
                flash(session, "Seleccione un estado válido para una orden existente.", "warning");
            }
            return DASHBOARD;
        }
        model.addAttribute("pendingCount", views.pendingOrderCount());
        model.addAttribute("productionCount", views.productionOrderCount());
        model.addAttribute("finishedCount", views.finishedOrderCount());
        model.addAttribute("lowStockCount", views.lowStockMaterialCount());
        model.addAttribute("orders", views.dashboardOrders());
        return "dashboard";
    }

    private String createOrder(HttpServletRequest request, HttpSession session, Model model, boolean post) {
        List<Map<String, Object>> variants = views.orderVariants();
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
                boolean created = production.createOrder(code, confirmedVariantId, confirmedQuantity, userId);
                if (created) {
                    model.addAttribute("message", "¡Orden de Producción " + code
                            + " creada exitosamente y los materiales han sido descontados del inventario!");
                    model.addAttribute("messageType", "success");
                    variantId = 0;
                    quantity = 0;
                } else {
                    model.addAttribute("message",
                            "No fue posible crear la orden: faltan materiales en inventario o la variante no tiene un BOM válido.");
                    model.addAttribute("messageType", "danger");
                }
            }
        }

        model.addAttribute("selectedVariant", variantId);
        model.addAttribute("selectedQuantity", quantity);
        if (post && (request.getParameter("calcular_insumos") != null
                || request.getParameter("calcular_maximo") != null)) {
            calculateOrder(model, variantId, quantity, request.getParameter("calcular_maximo") != null);
        }
        return "orders";
    }

    private void calculateOrder(Model model, int variantId, int quantity, boolean maximumRequested) {
        OrderPlanningService.OrderCalculation result =
                orderPlanning.calculate(variantId, quantity, maximumRequested);
        if (result.variantInfo() != null) {
            model.addAttribute("variantInfo", result.variantInfo());
        }
        if (result.message() != null) {
            model.addAttribute("message", result.message());
            model.addAttribute("messageType", "warning");
        }
        if (!result.bom().isEmpty()) {
            model.addAttribute("selectedQuantity", result.quantity());
            model.addAttribute("bom", result.bom());
            model.addAttribute("maximum", result.maximum());
            model.addAttribute("bottleneck", result.bottleneck());
            model.addAttribute("canCreate", result.canCreate());
        }
    }

    private String materials(HttpServletRequest request, HttpSession session, Model model, boolean post) {
        if (post) {
            materialAction(request, session);
            return "redirect:/app?action=materiales";
        }
        model.addAttribute("materials", views.materialsWithProviders());
        model.addAttribute("providers", views.providersByName());
        int editId = positiveInt(request, "edit_id");
        model.addAttribute("editingMaterial", editId > 0 ? views.materialById(editId) : null);
        model.addAttribute("movements", views.inventoryMovements());
        model.addAttribute("materialUnits", MATERIAL_UNITS);
        return "materials";
    }

    private void materialAction(HttpServletRequest request, HttpSession session) {
        String action = "";
        try {
            if (request.getParameter("guardar_material") != null) {
                action = "create";
                inventory.createMaterial(value(request, "codigo", ""), value(request, "nombre", ""),
                        value(request, "unidad_medida", ""), decimal(value(request, "stock_disponible", "0")),
                        decimal(value(request, "stock_minimo", "0")), optionalInt(request, "proveedor_id"),
                        sessionInteger(session, "usuario_id"));
                flash(session, "Material registrado correctamente.", "success");
            } else if (request.getParameter("editar_material") != null) {
                action = "update";
                inventory.updateMaterial(positiveInt(request, "id"), value(request, "codigo", ""),
                        value(request, "nombre", ""), value(request, "unidad_medida", ""),
                        decimal(value(request, "stock_disponible", "0")),
                        decimal(value(request, "stock_minimo", "0")), optionalInt(request, "proveedor_id"),
                        sessionInteger(session, "usuario_id"), value(request, "observacion_ajuste", "Ajuste de datos"));
                flash(session, "Material actualizado correctamente.", "success");
            } else if (request.getParameter("eliminar_material") != null) {
                action = "delete";
                inventory.deleteMaterial(positiveInt(request, "id"));
                flash(session, "Insumo eliminado correctamente.", "success");
            } else {
                return;
            }
        } catch (IllegalArgumentException ex) {
            flash(session, ex.getMessage(), "warning");
        } catch (DataIntegrityViolationException ex) {
            flash(session, "delete".equals(action)
                    ? "No se puede eliminar (en uso)."
                    : "No fue posible guardar el material; revisa que el código no esté registrado.", "danger");
        }
    }

    private String thirdParties(HttpServletRequest request, HttpSession session, Model model, boolean post) {
        if (post) {
            thirdPartyAction(request, session);
            String tab = "proveedores".equals(value(request, "tab_activa", "clientes"))
                    ? "proveedores" : "clientes";
            return "redirect:/app?action=terceros&tab=" + tab;
        }
        model.addAttribute("clients", views.clientsById());
        model.addAttribute("providers", views.providersById());
        String kind = value(request, "kind", "");
        String tab = "proveedores".equals(value(request, "tab", "clientes")) || "provider".equals(kind)
                ? "proveedores" : "clientes";
        int editId = positiveInt(request, "edit_id");
        model.addAttribute("editingClient", editId > 0 && "client".equals(value(request, "kind", ""))
                ? views.clientById(editId) : null);
        model.addAttribute("editingProvider", editId > 0 && "provider".equals(kind)
                ? views.providerById(editId) : null);
        model.addAttribute("activeTab", tab);
        return "third-parties";
    }

    private void thirdPartyAction(HttpServletRequest request, HttpSession session) {
        String action = value(request, "accion", "");
        int id = positiveInt(request, "id");
        try {
            switch (action) {
                case "crear_cliente" -> {
                    directory.saveClient(null, value(request, "empresa_nombre", ""),
                            value(request, "contacto", ""), value(request, "telefono", ""),
                            value(request, "direccion", ""));
                    flash(session, "Cliente guardado exitosamente.", "success");
                }
                case "editar_cliente" -> {
                    directory.saveClient(id, value(request, "empresa_nombre", ""),
                            value(request, "contacto", ""), value(request, "telefono", ""),
                            value(request, "direccion", ""));
                    flash(session, "Cliente actualizado exitosamente.", "success");
                }
                case "eliminar_cliente" -> {
                    directory.deleteClient(id);
                    flash(session, "Cliente eliminado correctamente.", "warning");
                }
                case "crear_proveedor" -> {
                    directory.saveProvider(null, value(request, "nombre", ""),
                            value(request, "contacto", ""), value(request, "telefono", ""),
                            value(request, "email", ""));
                    flash(session, "Proveedor guardado exitosamente.", "success");
                }
                case "editar_proveedor" -> {
                    directory.saveProvider(id, value(request, "nombre", ""),
                            value(request, "contacto", ""), value(request, "telefono", ""),
                            value(request, "email", ""));
                    flash(session, "Proveedor actualizado exitosamente.", "success");
                }
                case "eliminar_proveedor" -> {
                    directory.deleteProvider(id);
                    flash(session, "Proveedor eliminado correctamente.", "warning");
                }
                default -> flash(session, "Acción no válida.", "warning");
            }
        } catch (IllegalArgumentException ex) {
            flash(session, ex.getMessage(), "warning");
        } catch (DataIntegrityViolationException ex) {
            String message = action.contains("cliente")
                    ? "No se puede eliminar el cliente porque está asociado a despachos."
                    : "No se puede eliminar el proveedor porque tiene materiales vinculados.";
            flash(session, message, "danger");
        }
    }

    private String variants(HttpServletRequest request, Model model, boolean post) {
        if (post) {
            variantAction(request);
            return "redirect:/app?action=variantes";
        }
        model.addAttribute("products", views.productsByName());
        model.addAttribute("materials", views.materialsByName());
        model.addAttribute("variants", views.variantsWithStock());
        model.addAttribute("recipes", views.allRecipes());
        int editId = positiveInt(request, "edit_id");
        int editProductId = positiveInt(request, "edit_model_id");
        model.addAttribute("editingProduct",
                editProductId > 0 ? views.productById(editProductId) : null);
        model.addAttribute("editingVariant", editId > 0 ? views.variantForEdit(editId) : null);
        model.addAttribute("editingRecipe", editId > 0 ? views.recipesForEdit(editId) : List.of());
        model.addAttribute("genders", GENDERS);
        model.addAttribute("sizes", SIZES);
        return "variants";
    }

    private void variantAction(HttpServletRequest request) {
        String button = firstPresent(request, "crear_modelo", "editar_modelo", "eliminar_modelo",
                "crear_variante_bom", "editar_variante_bom", "eliminar_variante");
        try {
            switch (button) {
                case "crear_modelo" -> {
                    productCatalog.createProduct(value(request, "nombre_modelo", ""),
                            value(request, "descripcion", ""));
                    flash(request.getSession(), "Modelo creado con éxito.", "success");
                }
                case "editar_modelo" -> {
                    productCatalog.updateProduct(positiveInt(request, "id"),
                            value(request, "nombre_modelo", ""), value(request, "descripcion", ""));
                    flash(request.getSession(), "Modelo actualizado con éxito.", "success");
                }
                case "eliminar_modelo" -> {
                    productCatalog.deleteProduct(positiveInt(request, "id"));
                    flash(request.getSession(), "Modelo eliminado correctamente.", "success");
                }
                case "crear_variante_bom", "editar_variante_bom" -> saveVariant(request, button);
                case "eliminar_variante" -> {
                    productCatalog.deleteVariant(positiveInt(request, "id"));
                    flash(request.getSession(), "Variante eliminada.", "success");
                }
                default -> flash(request.getSession(), "Acción no válida.", "warning");
            }
        } catch (IllegalArgumentException ex) {
            flash(request.getSession(), ex.getMessage(), "warning");
        } catch (DataIntegrityViolationException ex) {
            String message = switch (button) {
                case "eliminar_variante" -> "No se puede eliminar la variante porque está asociada a órdenes o despachos.";
                case "eliminar_modelo" -> "No se puede eliminar el modelo porque alguna variante está asociada a órdenes o despachos.";
                default -> "No fue posible guardar los datos; revisa los valores y las relaciones.";
            };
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
        List<ProductCatalogService.RecipeLine> recipe = new ArrayList<>();
        if ((materialNames == null) != (quantityNames == null)
                || (materialNames != null && materialNames.length != quantityNames.length)) {
            throw new IllegalArgumentException("La lista de materiales está incompleta.");
        }
        if (materialNames != null && quantityNames != null) {
            for (int i = 0; i < materialNames.length; i++) {
                String rawMaterialId = materialNames[i] == null ? "" : materialNames[i].trim();
                String rawQuantity = quantityNames[i] == null ? "" : quantityNames[i].trim();
                if (rawMaterialId.isEmpty() && rawQuantity.isEmpty()) {
                    continue;
                }
                int materialId = parsePositiveInt(materialNames[i]);
                BigDecimal amount = decimal(quantityNames[i]);
                if (materialId <= 0 || amount.signum() <= 0) {
                    throw new IllegalArgumentException("Selecciona un material e indica una cantidad mayor a cero.");
                }
                recipe.add(new ProductCatalogService.RecipeLine(materialId, amount));
            }
        }
        Integer variantId = "editar_variante_bom".equals(button) ? id : null;
        productCatalog.saveVariant(variantId, productId, sku, gender, color, size, recipe);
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
                try {
                    production.assignSatellite(orderId, satelliteId, rate, LocalDate.parse(deadline));
                    model.addAttribute("message", "Asignación de taller actualizada correctamente.");
                    model.addAttribute("messageType", "success");
                } catch (DateTimeParseException | IllegalArgumentException ex) {
                    model.addAttribute("message", "La fecha, tarifa o selección del taller no es válida.");
                    model.addAttribute("messageType", "warning");
                }
            }
        }
        model.addAttribute("orders", views.ordersForRemission());
        model.addAttribute("satellites", views.satellitesByName());
        model.addAttribute("orderDetail", orderId > 0 ? views.orderDetails(orderId) : null);
        model.addAttribute("remissionMaterials", orderId > 0 ? views.remissionMaterials(orderId) : List.of());
        model.addAttribute("selectedOrder", orderId);
        return "remission";
    }

    private String dispatches(HttpServletRequest request, Model model, boolean post) {
        if (post) {
            dispatchAction(request);
            return "redirect:/app?action=despachos";
        }
        model.addAttribute("clients", views.clientsByCompany());
        model.addAttribute("variants", views.variantsForDispatch());
        model.addAttribute("dispatches", views.dispatchDetails());
        int editId = positiveInt(request, "edit_id");
        List<Map<String, Object>> editingItems = editId > 0
                ? views.dispatchDetailsById(editId) : List.of();
        model.addAttribute("editingDispatch",
                editingItems.isEmpty() ? null : editingItems.getFirst());
        model.addAttribute("editingDispatchItems", editingItems);
        return "dispatches";
    }

    private void dispatchAction(HttpServletRequest request) {
        boolean updating = request.getParameter("actualizar_despacho") != null;
        if (request.getParameter("registrar_despacho") != null || updating) {
            int clientId = positiveInt(request, "cliente_id");
            try {
                List<ProductionService.DispatchLine> items = dispatchLines(request, updating);
                if (clientId <= 0 || items.isEmpty()) {
                    throw new IllegalArgumentException("Seleccione cliente, variantes y cantidades válidos.");
                }
                String notes = value(request, "observaciones", "");
                if (updating) {
                    production.updateDispatch(positiveInt(request, "despacho_id"),
                            value(request, "codigo_despacho", ""), clientId, items, notes);
                    flash(request.getSession(), "Despacho actualizado correctamente.", "success");
                } else {
                    String code = "DESP-" + UUID.randomUUID().toString().substring(0, 6)
                            .toUpperCase(Locale.ROOT);
                    production.createDispatch(code, clientId, items, notes);
                    flash(request.getSession(), "Despacho " + code + " registrado con éxito.", "success");
                }
            } catch (IllegalArgumentException ex) {
                flash(request.getSession(), ex.getMessage(), "warning");
            } catch (DataIntegrityViolationException ex) {
                flash(request.getSession(),
                        "No se pudo guardar el despacho; revisa el cliente, las variantes y el inventario.",
                        "danger");
            }
        } else if (request.getParameter("anular_despacho") != null) {
            int dispatchId = positiveInt(request, "despacho_id");
            boolean annulled = production.cancelDispatch(dispatchId);
            flash(request.getSession(), annulled
                    ? "Despacho anulado y stock reingresado." : "Error al anular despacho.",
                    annulled ? "success" : "danger");
        }
    }

    private List<ProductionService.DispatchLine> dispatchLines(HttpServletRequest request, boolean editing) {
        String suffix = editing ? "_edit" : "";
        String[] variantIds = request.getParameterValues("variante_id" + suffix);
        String[] quantities = request.getParameterValues("cantidad" + suffix);
        if (variantIds == null || quantities == null || variantIds.length != quantities.length) {
            throw new IllegalArgumentException("La lista de variantes y cantidades está incompleta.");
        }
        List<ProductionService.DispatchLine> items = new ArrayList<>();
        for (int i = 0; i < variantIds.length; i++) {
            String variantId = variantIds[i] == null ? "" : variantIds[i].trim();
            String quantity = quantities[i] == null ? "" : quantities[i].trim();
            if (variantId.isEmpty() && quantity.isEmpty()) {
                continue;
            }
            int parsedVariantId = parsePositiveInt(variantId);
            int parsedQuantity = parsePositiveInt(quantity);
            if (parsedVariantId <= 0 || parsedQuantity <= 0) {
                throw new IllegalArgumentException("Selecciona una variante e indica una cantidad mayor a cero.");
            }
            items.add(new ProductionService.DispatchLine(parsedVariantId, parsedQuantity));
        }
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Agrega al menos una variante al despacho.");
        }
        return items;
    }

    private String users(HttpServletRequest request, Model model, boolean post) {
        if (post) {
            userAction(request);
            return "redirect:/app?action=usuarios";
        }
        model.addAttribute("users", views.usersById());
        int editId = positiveInt(request, "edit_id");
        model.addAttribute("editingUser", editId > 0 ? views.userById(editId) : null);
        return "users";
    }

    private void userAction(HttpServletRequest request) {
        HttpSession session = request.getSession();
        String action = value(request, "accion", "");
        int id = positiveInt(request, "id");
        String name = value(request, "nombre", "");
        String email = value(request, "email", "").trim();
        String role = value(request, "rol", "");
        String password = value(request, "password", "");
        try {
            switch (action) {
                case "crear" -> {
                    userManagement.create(name, email, role, password);
                    flash(session, "Usuario creado correctamente.", "success");
                }
                case "editar" -> {
                    userManagement.update(id, name, email, role, password);
                    flash(session, "Usuario actualizado correctamente.", "success");
                }
                case "eliminar" -> {
                    userManagement.delete(id, sessionInteger(session, "usuario_id"));
                    flash(session, "Usuario eliminado correctamente.", "warning");
                }
                default -> flash(session, "Acción no válida.", "warning");
            }
        } catch (IllegalArgumentException ex) {
            flash(session, ex.getMessage(), "danger");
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

    private static boolean isAdministrator() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMINISTRADOR".equals(authority.getAuthority()));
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
            throw new IllegalArgumentException("Ingresa una cantidad numérica válida.");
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
