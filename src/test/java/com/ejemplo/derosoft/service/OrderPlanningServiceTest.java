package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.repository.PortalReadRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderPlanningServiceTest {
    @Mock private PortalReadRepository reads;

    @InjectMocks
    private OrderPlanningService service;

    @Test
    void duplicateBomMaterialsAreAggregatedWhenCheckingStock() {
        when(reads.selectedVariant(4)).thenReturn(Map.of("id", 4, "nombre_modelo", "Chaqueta"));
        when(reads.recipeForCalculation(4)).thenReturn(List.of(recipeLine(), recipeLine()));

        OrderPlanningService.OrderCalculation result = service.calculate(4, 1, false);

        assertFalse(result.canCreate());
        assertEquals(0, result.maximum());
        assertEquals(Boolean.FALSE, result.bom().get(0).get("suficiente"));
        assertEquals(Boolean.FALSE, result.bom().get(1).get("suficiente"));
    }

    private static Map<String, Object> recipeLine() {
        Map<String, Object> line = new HashMap<>();
        line.put("material_id", 7);
        line.put("cantidad_requerida", new BigDecimal("1.00"));
        line.put("stock_disponible", new BigDecimal("1.50"));
        line.put("material", "Tela");
        line.put("unidad_medida", "metros");
        return line;
    }
}
