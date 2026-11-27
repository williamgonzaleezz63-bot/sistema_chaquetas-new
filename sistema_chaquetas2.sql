USE sistema_chaquetas;

-- Desactivar temporalmente revisión de claves foráneas para limpieza limpia
SET FOREIGN_KEY_CHECKS = 0;

TRUNCATE TABLE despacho_detalles;
TRUNCATE TABLE despachos;
TRUNCATE TABLE ordenes_produccion;
TRUNCATE TABLE bom_recetas;
TRUNCATE TABLE variantes_producto;
TRUNCATE TABLE productos;
TRUNCATE TABLE materiales;
TRUNCATE TABLE clientes;
TRUNCATE TABLE satelites;
TRUNCATE TABLE proveedores;

SET FOREIGN_KEY_CHECKS = 1;

-- =============================================
-- 1. PROVEEDORES DE MATERIA PRIMA
-- =============================================
INSERT INTO proveedores (id, nombre, contacto, telefono, email) VALUES
(1, 'Textiles Andina S.A.S.', 'Carlos Mendoza', '6015551010', 'ventas@textilesandina.com'),
(2, 'Cremalleras y Cierres del Norte', 'Mariana Gómez', '6015552020', 'pedidos@cremallerasnorte.com'),
(3, 'Hilos y Mercería Industrial', 'Roberto Silva', '6015553030', 'contacto@hilosindustrial.com');

-- =============================================
-- 2. TALLERES SATÉLITE
-- =============================================
INSERT INTO satelites (id, nombre_taller, encargado, telefono, direccion, tarifa_promedio_confeccion) VALUES
(1, 'Confecciones El Sol', 'Sonia Rodríguez', '3105554040', 'Calle 12 # 45-67, Barrio Alquería', 14500.00),
(2, 'Taller Moda Express', 'Jorge Ramírez', '3125555050', 'Carrera 68 # 18-22, Zona Industrial', 16000.00),
(3, 'Satélite TexConfección', 'Lucía Beltrán', '3155556060', 'Transversal 31 # 10-05, Venecia', 13800.00);

-- =============================================
-- 3. CLIENTES / DISTRIBUIDORES
-- =============================================
INSERT INTO clientes (id, empresa_nombre, contacto, telefono, direccion) VALUES
(1, 'Almacenes DeporteTotal', 'Andrea Vargas', '6015557070', 'Av. Cero # 11-40, Centro'),
(2, 'Tiendas Outdoor Expedition', 'Felipe Ortiz', '6015558080', 'Cc. Santa Fe Local 215'),
(3, 'Distribuidora Urbana S.A.', 'Camila Torres', '6015559090', 'Calle 80 # 65-10');

-- =============================================
-- 4. MATERIALES E INSUMOS (CON STOCK EN BODEGA)
-- =============================================
INSERT INTO materiales (id, codigo, nombre, unidad_medida, stock_disponible, stock_minimo, proveedor_id) VALUES
(1, 'MAT-TEL-NE', 'Tela Impermeable Taslan Negra', 'metros', 500.00, 50.00, 1),
(2, 'MAT-TEL-AZ', 'Tela Impermeable Taslan Azul', 'metros', 350.00, 50.00, 1),
(3, 'MAT-FOR-TE', 'Forro Térmico Microfleece', 'metros', 400.00, 40.00, 1),
(4, 'MAT-CRE-60', 'Cremallera Principal Reversible 60cm', 'unidades', 250.00, 30.00, 2),
(5, 'MAT-CRE-20', 'Cremallera Bolsillo 20cm', 'unidades', 600.00, 60.00, 2),
(6, 'MAT-HIL-NE', 'Carrete Hilo Poliéster Negro 5000m', 'carretes', 20.00, 3.00, 3),
(7, 'MAT-HIL-AZ', 'Carrete Hilo Poliéster Azul 5000m', 'carretes', 15.00, 3.00, 3),
(8, 'MAT-BOT-PR', 'Botón Broche de Presión Metálico', 'unidades', 1200.00, 100.00, 2);

-- =============================================
-- 5. MODELOS DE CHAQUETA (PRODUCTOS)
-- =============================================
INSERT INTO productos (id, nombre_modelo, descripcion) VALUES
(1, 'Chaqueta Rompevientos Alpha', 'Chaqueta liviana impermeable con capota ajustable y bolsillos laterales.'),
(2, 'Chaqueta Táctica Parka', 'Chaqueta térmica con forro acolchado, cierres reforzados y múltiples bolsillos.');

-- =============================================
-- 6. VARIANTES DE PRODUCTO
-- =============================================
INSERT INTO variantes_producto (id, producto_id, sku, genero, color, talla, stock_producto_terminado) VALUES
(1, 1, 'CH-ALP-H-NE-M', 'Hombre', 'Negro', 'M', 15),
(2, 1, 'CH-ALP-H-AZ-L', 'Hombre', 'Azul', 'L', 8),
(3, 1, 'CH-ALP-M-NE-S', 'Mujer', 'Negro', 'S', 25),
(4, 2, 'CH-PAR-U-NE-XL', 'Unisex', 'Negro', 'XL', 0);

-- =============================================
-- 7. LISTA DE MATERIALES (BOM - RECETAS POR CHAQUETA)
-- =============================================

-- Receta para 1 Chaqueta Alpha Hombre/Negra/M
INSERT INTO bom_recetas (variante_id, material_id, cantidad_requerida) VALUES
(1, 1, 1.50), -- 1.5 metros Tela Negra
(1, 3, 1.20), -- 1.2 metros Forro Térmico
(1, 4, 1.00), -- 1 Cremallera 60cm
(1, 5, 2.00), -- 2 Cremalleras Bolsillo
(1, 6, 0.05), -- 0.05 Carretes Hilo Negro
(1, 8, 4.00); -- 4 Botones Broche

-- Receta para 1 Chaqueta Alpha Hombre/Azul/L
INSERT INTO bom_recetas (variante_id, material_id, cantidad_requerida) VALUES
(2, 2, 1.65), -- 1.65 metros Tela Azul
(2, 3, 1.30), -- 1.30 metros Forro Térmico
(2, 4, 1.00), -- 1 Cremallera 60cm
(2, 5, 2.00), -- 2 Cremalleras Bolsillo
(2, 7, 0.05), -- 0.05 Carretes Hilo Azul
(2, 8, 4.00); -- 4 Botones Broche

-- Receta para 1 Chaqueta Alpha Mujer/Negra/S
INSERT INTO bom_recetas (variante_id, material_id, cantidad_requerida) VALUES
(3, 1, 1.35), -- 1.35 metros Tela Negra
(3, 3, 1.10), -- 1.10 metros Forro Térmico
(3, 4, 1.00), -- 1 Cremallera 60cm
(3, 5, 2.00), -- 2 Cremalleras Bolsillo
(3, 6, 0.05), -- 0.05 Carretes Hilo Negro
(3, 8, 4.00); -- 4 Botones Broche

-- Receta para 1 Parka Unisex/Negra/XL
INSERT INTO bom_recetas (variante_id, material_id, cantidad_requerida) VALUES
(4, 1, 2.10), -- 2.10 metros Tela Negra
(4, 3, 1.80), -- 1.80 metros Forro Térmico
(4, 4, 1.00), -- 1 Cremallera 60cm
(4, 5, 4.00), -- 4 Cremalleras Bolsillo
(4, 6, 0.08), -- 0.08 Carretes Hilo Negro
(4, 8, 8.00); -- 8 Botones Broche

-- =============================================
-- 8. ÓRDENES DE PRODUCCIÓN (EJEMPLOS)
-- =============================================
INSERT INTO ordenes_produccion (id, codigo_op, variante_id, satelite_id, cantidad_a_fabricar, estado, tarifa_pactada, fecha_creacion, fecha_limite) VALUES
(1, 'OP-2026-001', 1, 1, 50, 'En Produccion', 14500.00, '2026-09-01 08:30:00', '2026-09-15'),
(2, 'OP-2026-002', 2, 2, 30, 'Asignada', 16000.00, '2026-09-03 10:15:00', '2026-09-18'),
(3, 'OP-2026-003', 3, 1, 40, 'Finalizada', 14500.00, '2026-08-20 09:00:00', '2026-09-02'),
(4, 'OP-2026-004', 4, NULL, 20, 'Pendiente', 0.00, '2026-09-07 14:20:00', NULL);

-- =============================================
-- 9. HISTORIAL DE DESPACHOS (EJEMPLO)
-- =============================================
INSERT INTO despachos (id, codigo_despacho, cliente_id, fecha_despacho, observaciones) VALUES
(1, 'DESP-8A2F1C', 1, '2026-09-05 11:30:00', 'Despacho inicial entregado por Servientrega Guía #889412');

INSERT INTO despacho_detalles (id, despacho_id, variante_id, cantidad) VALUES
(1, 1, 3, 15);