package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.entity.BomReceta;
import com.ejemplo.derosoft.persistence.entity.Material;
import com.ejemplo.derosoft.persistence.entity.Producto;
import com.ejemplo.derosoft.persistence.entity.VarianteProducto;
import com.ejemplo.derosoft.persistence.repository.BomRecetaRepository;
import com.ejemplo.derosoft.persistence.repository.MaterialRepository;
import com.ejemplo.derosoft.persistence.repository.ProductoRepository;
import com.ejemplo.derosoft.persistence.repository.VarianteProductoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ProductCatalogService {
    private static final Set<String> GENDERS = Set.of("Hombre", "Mujer", "Unisex");
    private static final Set<String> SIZES = Set.of("XS", "S", "M", "L", "XL", "XXL");

    private final ProductoRepository productos;
    private final VarianteProductoRepository variantes;
    private final MaterialRepository materiales;
    private final BomRecetaRepository recetas;

    public ProductCatalogService(ProductoRepository productos, VarianteProductoRepository variantes,
                                 MaterialRepository materiales, BomRecetaRepository recetas) {
        this.productos = productos;
        this.variantes = variantes;
        this.materiales = materiales;
        this.recetas = recetas;
    }

    @Transactional
    public Producto createProduct(String name, String description) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre del modelo es obligatorio.");
        }
        Producto product = new Producto();
        product.setNombreModelo(name.trim());
        product.setDescripcion(description);
        return productos.save(product);
    }

    @Transactional
    public Producto updateProduct(int id, String name, String description) {
        if (id <= 0 || name == null || name.isBlank()) {
            throw new IllegalArgumentException("Selecciona un modelo y proporciona un nombre válido.");
        }
        Producto product = productos.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El modelo no existe."));
        product.setNombreModelo(name.trim());
        product.setDescripcion(description);
        return productos.save(product);
    }

    @Transactional
    public void deleteProduct(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Selecciona un modelo válido.");
        }
        Producto product = productos.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El modelo no existe."));
        List<VarianteProducto> productVariants = variantes.findAllByProducto_Id(id);
        for (VarianteProducto variant : productVariants) {
            recetas.deleteAllByVariante_Id(variant.getId());
        }
        variantes.deleteAll(productVariants);
        productos.delete(product);
    }

    @Transactional
    public VarianteProducto saveVariant(Integer id, int productId, String sku, String gender, String color,
                                        String size, List<RecipeLine> recipeLines) {
        if (productId <= 0 || sku == null || sku.isBlank() || color == null || color.isBlank()
                || !GENDERS.contains(gender) || !SIZES.contains(size) || recipeLines == null) {
            throw new IllegalArgumentException("Completa los datos de la variante con valores válidos.");
        }
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Selecciona una variante válida.");
        }
        if (recipeLines.isEmpty()) {
            throw new IllegalArgumentException("Agrega al menos un material a la receta BOM.");
        }
        Set<Integer> materialIds = new HashSet<>();
        for (RecipeLine line : recipeLines) {
            if (line == null || line.materialId() <= 0 || line.quantity() == null || line.quantity().signum() <= 0
                    || !materialIds.add(line.materialId())) {
                throw new IllegalArgumentException("Revisa los materiales y cantidades de la receta.");
            }
        }

        Producto product = productos.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("El modelo seleccionado no existe."));
        VarianteProducto variant = id == null ? new VarianteProducto()
                : variantes.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("La variante no existe."));
        variant.setProducto(product);
        variant.setSku(sku.trim());
        variant.setGenero(gender);
        variant.setColor(color.trim());
        variant.setTalla(size);
        if (variant.getStockProductoTerminado() == null) {
            variant.setStockProductoTerminado(0);
        }
        variant = variantes.save(variant);

        if (id != null) {
            recetas.deleteAllByVariante_Id(variant.getId());
        }
        for (RecipeLine line : recipeLines) {
            Material material = materiales.findById(line.materialId())
                    .orElseThrow(() -> new IllegalArgumentException("Uno de los materiales no existe."));
            BomReceta recipe = new BomReceta();
            recipe.setVariante(variant);
            recipe.setMaterial(material);
            recipe.setCantidadRequerida(line.quantity());
            recetas.save(recipe);
        }
        return variant;
    }

    @Transactional
    public void deleteVariant(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Selecciona una variante válida.");
        }
        VarianteProducto variant = variantes.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("La variante no existe."));
        recetas.deleteAllByVariante_Id(variant.getId());
        variantes.deleteById(id);
    }

    public record RecipeLine(int materialId, BigDecimal quantity) {
    }
}
