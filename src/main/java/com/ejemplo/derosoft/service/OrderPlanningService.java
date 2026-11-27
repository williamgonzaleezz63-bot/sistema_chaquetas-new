package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.repository.PortalReadRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

        int maximum = Integer.MAX_VALUE;
        String bottleneck = "";
        for (Map<String, Object> item : recipe) {
            BigDecimal consumption = decimal(item.get("cantidad_requerida"));
            BigDecimal stock = decimal(item.get("stock_disponible"));
            int possible = consumption.signum() > 0
                    ? stock.divide(consumption, 0, RoundingMode.FLOOR).intValue()
                    : Integer.MAX_VALUE;
            if (possible < maximum) {
                maximum = possible;
                bottleneck = item.get("material") + " (Disponible: "
                        + stock.setScale(2, RoundingMode.HALF_UP) + " "
                        + item.get("unidad_medida") + ")";
            }
        }
        maximum = maximum == Integer.MAX_VALUE ? 0 : maximum;

        int quantity = maximumRequested ? maximum : requestedQuantity;
        boolean enough = true;
        for (Map<String, Object> item : recipe) {
            BigDecimal required = decimal(item.get("cantidad_requerida"))
                    .multiply(BigDecimal.valueOf(Math.max(quantity, 0)));
            boolean sufficient = decimal(item.get("stock_disponible")).compareTo(required) >= 0;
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
