package com.ejemplo.derosoft.web.api;

import com.ejemplo.derosoft.security.PortalUserDetails;
import com.ejemplo.derosoft.service.BusinessDirectoryService;
import com.ejemplo.derosoft.service.InventoryService;
import com.ejemplo.derosoft.service.OrderPlanningService;
import com.ejemplo.derosoft.service.PortalViewService;
import com.ejemplo.derosoft.service.ProductCatalogService;
import com.ejemplo.derosoft.service.ProductionService;
import com.ejemplo.derosoft.service.UserManagementService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class PortalApiController {
    private final PortalViewService views;
    private final InventoryService inventory;
    private final BusinessDirectoryService directory;
    private final ProductCatalogService catalog;
    private final ProductionService production;
    private final UserManagementService users;
    private final OrderPlanningService planning;

    public PortalApiController(PortalViewService views, InventoryService inventory,
                               BusinessDirectoryService directory, ProductCatalogService catalog,
                               ProductionService production, UserManagementService users,
                               OrderPlanningService planning) {
        this.views = views;
        this.inventory = inventory;
        this.directory = directory;
        this.catalog = catalog;
        this.production = production;
        this.users = users;
        this.planning = planning;
    }

    @GetMapping("/users")
    public List<Map<String, Object>> users() {
        return views.usersById();
    }

    @GetMapping("/users/{id}")
    public Map<String, Object> user(@PathVariable int id) {
        return require(views.userById(id), "El usuario no existe.");
    }

    @PostMapping("/users")
    public ResponseEntity<Map<String, Object>> createUser(@RequestBody UserRequest request) {
        var saved = users.create(request.name(), request.email(), request.role(), request.password());
        return created("/api/v1/users/" + saved.getId(), user(saved.getId()));
    }

    @PutMapping("/users/{id}")
    public Map<String, Object> updateUser(@PathVariable int id, @RequestBody UserRequest request) {
        users.update(id, request.name(), request.email(), request.role(), request.password());
        return user(id);
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable int id,
                                           @AuthenticationPrincipal PortalUserDetails currentUser) {
        users.delete(id, currentUser.getId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/materials")
    public List<Map<String, Object>> materials() {
        return views.materialsWithProviders();
    }

    @GetMapping("/materials/{id}")
    public Map<String, Object> material(@PathVariable int id) {
        return require(views.materialById(id), "El material no existe.");
    }

    @PostMapping("/materials")
    public ResponseEntity<Map<String, Object>> createMaterial(@RequestBody MaterialRequest request,
                                                               @AuthenticationPrincipal PortalUserDetails user) {
        var saved = inventory.createMaterial(request.code(), request.name(), request.unit(),
                request.stock(), request.minimumStock(), request.providerId(), user.getId());
        return created("/api/v1/materials/" + saved.getId(), material(saved.getId()));
    }

    @PutMapping("/materials/{id}")
    public Map<String, Object> updateMaterial(@PathVariable int id, @RequestBody MaterialRequest request,
                                              @AuthenticationPrincipal PortalUserDetails user) {
        inventory.updateMaterial(id, request.code(), request.name(), request.unit(),
                request.stock(), request.minimumStock(), request.providerId(), user.getId(), request.note());
        return material(id);
    }

    @DeleteMapping("/materials/{id}")
    public ResponseEntity<Void> deleteMaterial(@PathVariable int id) {
        inventory.deleteMaterial(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/clients")
    public List<Map<String, Object>> clients() {
        return views.clientsById();
    }

    @GetMapping("/clients/{id}")
    public Map<String, Object> client(@PathVariable int id) {
        return require(views.clientById(id), "El cliente no existe.");
    }

    @PostMapping("/clients")
    public ResponseEntity<Map<String, Object>> createClient(@RequestBody ClientRequest request) {
        var saved = directory.saveClient(null, request.name(), request.contact(), request.phone(), request.address());
        return created("/api/v1/clients/" + saved.getId(), client(saved.getId()));
    }

    @PutMapping("/clients/{id}")
    public Map<String, Object> updateClient(@PathVariable int id, @RequestBody ClientRequest request) {
        directory.saveClient(id, request.name(), request.contact(), request.phone(), request.address());
        return client(id);
    }

    @DeleteMapping("/clients/{id}")
    public ResponseEntity<Void> deleteClient(@PathVariable int id) {
        directory.deleteClient(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/providers")
    public List<Map<String, Object>> providers() {
        return views.providersById();
    }

    @GetMapping("/providers/{id}")
    public Map<String, Object> provider(@PathVariable int id) {
        return require(views.providerById(id), "El proveedor no existe.");
    }

    @PostMapping("/providers")
    public ResponseEntity<Map<String, Object>> createProvider(@RequestBody ProviderRequest request) {
        var saved = directory.saveProvider(null, request.name(), request.contact(), request.phone(), request.email());
        return created("/api/v1/providers/" + saved.getId(), provider(saved.getId()));
    }

    @PutMapping("/providers/{id}")
    public Map<String, Object> updateProvider(@PathVariable int id, @RequestBody ProviderRequest request) {
        directory.saveProvider(id, request.name(), request.contact(), request.phone(), request.email());
        return provider(id);
    }

    @DeleteMapping("/providers/{id}")
    public ResponseEntity<Void> deleteProvider(@PathVariable int id) {
        directory.deleteProvider(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/satellites")
    public List<Map<String, Object>> satellites() {
        return views.satellitesByName();
    }

    @GetMapping("/satellites/{id}")
    public Map<String, Object> satellite(@PathVariable int id) {
        return require(views.satelliteById(id), "El taller no existe.");
    }

    @PostMapping("/satellites")
    public ResponseEntity<Map<String, Object>> createSatellite(@RequestBody SatelliteRequest request) {
        var saved = directory.saveSatellite(null, request.name(), request.contact(), request.phone(),
                request.address(), request.averageRate());
        return created("/api/v1/satellites/" + saved.getId(), satellite(saved.getId()));
    }

    @PutMapping("/satellites/{id}")
    public Map<String, Object> updateSatellite(@PathVariable int id, @RequestBody SatelliteRequest request) {
        directory.saveSatellite(id, request.name(), request.contact(), request.phone(),
                request.address(), request.averageRate());
        return satellite(id);
    }

    @DeleteMapping("/satellites/{id}")
    public ResponseEntity<Void> deleteSatellite(@PathVariable int id) {
        directory.deleteSatellite(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/products")
    public List<Map<String, Object>> products() {
        return views.productsByName();
    }

    @GetMapping("/products/{id}")
    public Map<String, Object> product(@PathVariable int id) {
        return require(views.productById(id), "El modelo no existe.");
    }

    @PostMapping("/products")
    public ResponseEntity<Map<String, Object>> createProduct(@RequestBody ProductRequest request) {
        var saved = catalog.createProduct(request.name(), request.description());
        return created("/api/v1/products/" + saved.getId(), product(saved.getId()));
    }

    @PutMapping("/products/{id}")
    public Map<String, Object> updateProduct(@PathVariable int id, @RequestBody ProductRequest request) {
        catalog.updateProduct(id, request.name(), request.description());
        return product(id);
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable int id) {
        catalog.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/variants")
    public List<Map<String, Object>> variants() {
        return views.variantsWithStock();
    }

    @GetMapping("/variants/{id}")
    public Map<String, Object> variant(@PathVariable int id) {
        Map<String, Object> result = require(views.variantForEdit(id), "La variante no existe.");
        result.put("recipe", views.recipesForEdit(id));
        return result;
    }

    @PostMapping("/variants")
    public ResponseEntity<Map<String, Object>> createVariant(@RequestBody VariantRequest request) {
        var saved = catalog.saveVariant(null, request.productId(), request.sku(), request.gender(),
                request.color(), request.size(), recipeLines(request.recipe()));
        return created("/api/v1/variants/" + saved.getId(), variant(saved.getId()));
    }

    @PutMapping("/variants/{id}")
    public Map<String, Object> updateVariant(@PathVariable int id, @RequestBody VariantRequest request) {
        catalog.saveVariant(id, request.productId(), request.sku(), request.gender(),
                request.color(), request.size(), recipeLines(request.recipe()));
        return variant(id);
    }

    @DeleteMapping("/variants/{id}")
    public ResponseEntity<Void> deleteVariant(@PathVariable int id) {
        catalog.deleteVariant(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/orders")
    public List<Map<String, Object>> orders() {
        return views.dashboardOrders();
    }

    @GetMapping("/orders/planning")
    public OrderPlanningService.OrderCalculation orderPlanning(
            @RequestParam int variantId,
            @RequestParam(defaultValue = "0") int quantity,
            @RequestParam(defaultValue = "false") boolean maximum) {
        return planning.calculate(variantId, quantity, maximum);
    }

    @GetMapping("/orders/{id}")
    public Map<String, Object> order(@PathVariable int id) {
        return require(views.orderDetails(id), "La orden no existe.");
    }

    @GetMapping("/orders/code/{code}")
    public Map<String, Object> orderByCode(@PathVariable String code) {
        return require(views.orderDetailsByCode(code), "La orden no existe.");
    }

    @PostMapping("/orders")
    public ResponseEntity<Map<String, Object>> createOrder(@RequestBody OrderRequest request,
                                                            @AuthenticationPrincipal PortalUserDetails user) {
        String code = "OP-" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 10).toUpperCase(java.util.Locale.ROOT);
        boolean created = production.createOrder(code, request.variantId(), request.quantity(), user.getId());
        if (!created) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No hay receta o existencias suficientes para crear la orden.");
        }
        Map<String, Object> result = Map.of("code", code, "status", "Pendiente");
        return created("/api/v1/orders/code/" + code, result);
    }

    @PutMapping("/orders/{id}/state")
    public Map<String, Object> updateOrderState(@PathVariable int id, @RequestBody OrderStateRequest request) {
        if (!production.changeOrderState(id, request.state())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La orden no existe o no admite ese cambio de estado.");
        }
        return order(id);
    }

    @PutMapping("/orders/{id}/assignment")
    public Map<String, Object> assignOrder(@PathVariable int id, @RequestBody AssignmentRequest request) {
        production.assignSatellite(id, request.satelliteId(), request.rate(), request.deadline());
        return order(id);
    }

    @DeleteMapping("/orders/{id}")
    public ResponseEntity<Map<String, String>> deleteOrder(@PathVariable int id) {
        require(views.orderDetails(id), "La orden no existe.");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "error", "operation_not_allowed",
                "message", "Las órdenes conservan historial de consumo de materiales y no se eliminan."));
    }

    @GetMapping("/dispatches")
    public List<Map<String, Object>> dispatches() {
        return views.dispatchDetails();
    }

    @GetMapping("/dispatches/{id}")
    public List<Map<String, Object>> dispatch(@PathVariable int id) {
        List<Map<String, Object>> result = views.dispatchDetailsById(id);
        if (result.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El despacho no existe.");
        }
        return result;
    }

    @PostMapping("/dispatches")
    public ResponseEntity<List<Map<String, Object>>> createDispatch(@RequestBody DispatchRequest request) {
        String code = "DES-" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 12).toUpperCase(java.util.Locale.ROOT);
        var saved = production.createDispatch(code, request.clientId(), dispatchLines(request.items()),
                request.notes());
        return created("/api/v1/dispatches/" + saved.getId(), dispatch(saved.getId()));
    }

    @PutMapping("/dispatches/{id}")
    public List<Map<String, Object>> updateDispatch(@PathVariable int id, @RequestBody DispatchRequest request) {
        String code = request.code();
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("El código del despacho es obligatorio para actualizarlo.");
        }
        production.updateDispatch(id, code, request.clientId(), dispatchLines(request.items()), request.notes());
        return dispatch(id);
    }

    @DeleteMapping("/dispatches/{id}")
    public ResponseEntity<Void> deleteDispatch(@PathVariable int id) {
        if (!production.cancelDispatch(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El despacho no existe.");
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/reports/dashboard")
    public Map<String, Object> dashboardReport() {
        return Map.of("pendingOrders", views.pendingOrderCount(),
                "inProductionOrders", views.productionOrderCount(),
                "finishedOrders", views.finishedOrderCount(),
                "lowStockMaterials", views.lowStockMaterialCount(),
                "orders", views.dashboardOrders());
    }

    @GetMapping("/reports/inventory-movements")
    public List<Map<String, Object>> inventoryReport() {
        return views.inventoryMovements();
    }

    @GetMapping(value = "/reports/orders.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportOrders() {
        List<Map<String, Object>> orders = views.dashboardOrders();
        StringBuilder csv = new StringBuilder("codigo_op,estado,cantidad_a_fabricar,nombre_modelo,sku,fecha_limite\n");
        for (Map<String, Object> order : orders) {
            csv.append(csv(order.get("codigo_op"))).append(',')
                    .append(csv(order.get("estado"))).append(',')
                    .append(csv(order.get("cantidad_a_fabricar"))).append(',')
                    .append(csv(order.get("nombre_modelo"))).append(',')
                    .append(csv(order.get("sku"))).append(',')
                    .append(csv(order.get("fecha_limite"))).append('\n');
        }
        return csvResponse("ordenes.csv", csv);
    }

    @GetMapping(value = "/reports/inventory-movements.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportInventoryMovements() {
        List<Map<String, Object>> movements = views.inventoryMovements();
        StringBuilder csv = new StringBuilder("fecha,material,tipo_movimiento,cantidad,stock_anterior,stock_nuevo,usuario,observacion\n");
        for (Map<String, Object> movement : movements) {
            csv.append(csv(movement.get("fecha"))).append(',')
                    .append(csv(movement.get("material"))).append(',')
                    .append(csv(movement.get("tipo_movimiento"))).append(',')
                    .append(csv(movement.get("cantidad"))).append(',')
                    .append(csv(movement.get("stock_anterior"))).append(',')
                    .append(csv(movement.get("stock_nuevo"))).append(',')
                    .append(csv(movement.get("usuario"))).append(',')
                    .append(csv(movement.get("observacion"))).append('\n');
        }
        return csvResponse("movimientos-inventario.csv", csv);
    }

    private static List<ProductCatalogService.RecipeLine> recipeLines(List<RecipeRequest> recipe) {
        if (recipe == null) {
            throw new IllegalArgumentException("La lista de materiales es obligatoria.");
        }
        List<ProductCatalogService.RecipeLine> result = new ArrayList<>();
        for (RecipeRequest line : recipe) {
            if (line == null) {
                throw new IllegalArgumentException("La receta contiene una línea vacía.");
            }
            result.add(new ProductCatalogService.RecipeLine(line.materialId(), line.quantity()));
        }
        return result;
    }

    private static List<ProductionService.DispatchLine> dispatchLines(List<DispatchItem> items) {
        if (items == null) {
            throw new IllegalArgumentException("La lista de productos del despacho es obligatoria.");
        }
        List<ProductionService.DispatchLine> result = new ArrayList<>();
        for (DispatchItem item : items) {
            if (item == null) {
                throw new IllegalArgumentException("El despacho contiene una línea vacía.");
            }
            result.add(new ProductionService.DispatchLine(item.variantId(), item.quantity()));
        }
        return result;
    }

    private static Map<String, Object> require(Map<String, Object> result, String message) {
        if (result == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, message);
        }
        return result;
    }

    private static <T> ResponseEntity<T> created(String location, T body) {
        return ResponseEntity.created(URI.create(location)).body(body);
    }

    private static ResponseEntity<byte[]> csvResponse(String fileName, StringBuilder csv) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String csv(Object value) {
        String text = value == null ? "" : value.toString();
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    public record UserRequest(String name, String email, String role, String password) {
    }

    public record MaterialRequest(String code, String name, String unit, BigDecimal stock,
                                  BigDecimal minimumStock, Integer providerId, String note) {
    }

    public record ClientRequest(String name, String contact, String phone, String address) {
    }

    public record ProviderRequest(String name, String contact, String phone, String email) {
    }

    public record SatelliteRequest(String name, String contact, String phone, String address,
                                   BigDecimal averageRate) {
    }

    public record ProductRequest(String name, String description) {
    }

    public record VariantRequest(int productId, String sku, String gender, String color,
                                 String size, List<RecipeRequest> recipe) {
    }

    public record RecipeRequest(int materialId, BigDecimal quantity) {
    }

    public record OrderRequest(int variantId, int quantity) {
    }

    public record OrderStateRequest(String state) {
    }

    public record AssignmentRequest(int satelliteId, BigDecimal rate, LocalDate deadline) {
    }

    public record DispatchRequest(String code, int clientId, List<DispatchItem> items, String notes) {
    }

    public record DispatchItem(int variantId, int quantity) {
    }
}
