package com.ejemplo.derosoft.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductCatalogServiceTest {
    @Test
    void variantRequiresAtLeastOneBomMaterial() {
        ProductCatalogService service = new ProductCatalogService(null, null, null, null);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.saveVariant(null, 1, "SKU-1", "Hombre", "Negro", "M", List.of()));

        assertEquals("Agrega al menos un material a la receta BOM.", exception.getMessage());
    }
}
