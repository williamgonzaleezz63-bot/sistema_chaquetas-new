package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.repository.PortalReadRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrderPlanningService {
    private final PortalReadRepository reads;

    public OrderPlanningService(PortalReadRepository reads) {
        this.reads = reads;
    }

    public OrderCalculation calculate(int variantId, int requestedQuantity, boolean maximumRequested) {
        if (variantId <= 0) {
            return OrderCalculation.message("Por favor seleccione una variante de la lista.");
        }

        Map<String, Object> variant = reads.selectedVariant(variantId);
        if (variant == null) {
            return OrderCalculation.message("La variante seleccionada no existe.");
        }

        List<Map<String, Object>> recipe = reads.recipeForCalculation(variantId);
        if (recipe.isEmpty()) {
            return OrderCalculation.message(
                    "La variante seleccionada no tiene una lista de materiales (BOM) registrada.");
        }

        Map<Object, BigDecimal> consumptionByMaterial = new LinkedHashMap<>();
        Map<Object, BigDecimal> stockByMaterial = new LinkedHashMap<>();
        Map<Object, Map<String, Object>> itemByMaterial = new LinkedHashMap<>();
        for (Map<String, Object> item : recipe) {
            Object materialId = item.get("material_id");
            consumptionByMaterial.merge(materialId, decimal(item.get("cantidad_requerida")), BigDecimal::add);
            stockByMaterial.put(materialId, decimal(item.get("stock_disponible")));
            itemByMaterial.putIfAbsent(materialId, item);
        }

        int maximum = Integer.MAX_VALUE;
        String bottleneck = "";
        for (Object materialId : consumptionByMaterial.keySet()) {
            BigDecimal consumption = consumptionByMaterial.get(materialId);
            BigDecimal stock = stockByMaterial.get(materialId);
            int possible = consumption.signum() > 0
                    ? stock.divide(consumption, 0, RoundingMode.FLOOR).intValue()
                    : Integer.MAX_VALUE;
            if (possible < maximum) {
                maximum = possible;
                Map<String, Object> item = itemByMaterial.get(materialId);
                bottleneck = item.get("material") + " (Disponible: "
                        + stock.setScale(2, RoundingMode.HALF_UP) + " "
                        + item.get("unidad_medida") + ")";
            }
        }
        maximum = maximum == Integer.MAX_VALUE ? 0 : maximum;

        int quantity = maximumRequested ? maximum : requestedQuantity;
        Map<Object, Boolean> sufficientByMaterial = new LinkedHashMap<>();
        for (Object materialId : consumptionByMaterial.keySet()) {
            BigDecimal required = consumptionByMaterial.get(materialId)
                    .multiply(BigDecimal.valueOf(Math.max(quantity, 0)));
            sufficientByMaterial.put(materialId, stockByMaterial.get(materialId).compareTo(required) >= 0);
        }
        boolean enough = true;
        for (Map<String, Object> item : recipe) {
            BigDecimal required = decimal(item.get("cantidad_requerida"))
                    .multiply(BigDecimal.valueOf(Math.max(quantity, 0)));
            boolean sufficient = sufficientByMaterial.get(item.get("material_id"));
            item.put("total_requerido", required);
            item.put("suficiente", sufficient);
            enough &= sufficient;
        }

        String message = !maximumRequested && requestedQuantity <= 0
                ? "Ingrese una cantidad a fabricar válida mayor a cero o use el botón de Máximo Fabricable."
                : null;
        return new OrderCalculation(variant, recipe, quantity, maximum, bottleneck,
                enough && quantity > 0, message);
    }

    private static BigDecimal decimal(Object value) {
        try {
            return new BigDecimal(value == null ? "0" : value.toString().trim());
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    public record OrderCalculation(Map<String, Object> variantInfo, List<Map<String, Object>> bom,
                                   int quantity, int maximum, String bottleneck, boolean canCreate,
                                   String message) {
        private static OrderCalculation message(String message) {
            return new OrderCalculation(null, List.of(), 0, 0, "", false, message);
        }
    }
}
