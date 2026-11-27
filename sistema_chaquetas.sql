drop database if exists sistema_chaquetas;
CREATE DATABASE IF NOT EXISTS sistema_chaquetas DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE sistema_chaquetas;

-- 1. TABLA DE USUARIOS Y ROLES
CREATE TABLE usuarios (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    rol ENUM('administrador', 'almacen', 'satelite') NOT NULL DEFAULT 'almacen',
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. TERCEROS (Proveedores, Satélites, Clientes)
CREATE TABLE proveedores (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    contacto VARCHAR(100),
    telefono VARCHAR(20),
    email VARCHAR(100)
) ENGINE=InnoDB;

CREATE TABLE satelites (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre_taller VARCHAR(100) NOT NULL,
    encargado VARCHAR(100),
    telefono VARCHAR(20),
    direccion VARCHAR(150),
    tarifa_promedio_confeccion DECIMAL(10, 2) DEFAULT 0.00
) ENGINE=InnoDB;

CREATE TABLE clientes (
    id INT AUTO_INCREMENT PRIMARY KEY,
    empresa_nombre VARCHAR(100) NOT NULL,
    contacto VARCHAR(100),
    telefono VARCHAR(20),
    direccion VARCHAR(150)
) ENGINE=InnoDB;

-- 3. CATÁLOGO DE INSUMOS / MATERIALES
CREATE TABLE materiales (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo VARCHAR(30) UNIQUE NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    unidad_medida ENUM('metros', 'unidades', 'rollos', 'carretes') NOT NULL,
    stock_disponible DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    stock_minimo DECIMAL(10, 2) DEFAULT 10.00,
    proveedor_id INT,
    FOREIGN KEY (proveedor_id) REFERENCES proveedores(id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 4. CATÁLOGO DE PRODUCTOS (MODELOS)
CREATE TABLE productos (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre_modelo VARCHAR(100) NOT NULL,
    descripcion TEXT,
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 5. VARIANTES DE PRODUCTO
CREATE TABLE variantes_producto (
    id INT AUTO_INCREMENT PRIMARY KEY,
    producto_id INT NOT NULL,
    sku VARCHAR(50) UNIQUE NOT NULL,
    genero ENUM('Hombre', 'Mujer', 'Unisex') NOT NULL,
    color VARCHAR(30) NOT NULL,
    talla ENUM('XS', 'S', 'M', 'L', 'XL', 'XXL') NOT NULL,
    stock_producto_terminado INT DEFAULT 0,
    FOREIGN KEY (producto_id) REFERENCES productos(id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 6. RECETA / LISTA DE MATERIALES (BOM - Bill of Materials)
CREATE TABLE bom_recetas (
    id INT AUTO_INCREMENT PRIMARY KEY,
    variante_id INT NOT NULL,
    material_id INT NOT NULL,
    cantidad_requerida DECIMAL(10, 2) NOT NULL COMMENT 'Cantidad de insumo para fabricar 1 chaqueta',
    FOREIGN KEY (variante_id) REFERENCES variantes_producto(id) ON DELETE CASCADE ON UPDATE CASCADE,
    FOREIGN KEY (material_id) REFERENCES materiales(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    UNIQUE KEY receta_unica (variante_id, material_id)
) ENGINE=InnoDB;

-- 7. ÓRDENES DE PRODUCCIÓN (OP)
CREATE TABLE ordenes_produccion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo_op VARCHAR(20) UNIQUE NOT NULL,
    variante_id INT NOT NULL,
    satelite_id INT NULL,
    cantidad_a_fabricar INT NOT NULL,
    estado ENUM('Pendiente', 'Asignada', 'En Produccion', 'Finalizada', 'Entregada') DEFAULT 'Pendiente',
    tarifa_pactada DECIMAL(10, 2) DEFAULT 0.00,
    fecha_creacion DATETIME DEFAULT CURRENT_TIMESTAMP,
    fecha_limite DATE,
    FOREIGN KEY (variante_id) REFERENCES variantes_producto(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    FOREIGN KEY (satelite_id) REFERENCES satelites(id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 8. DESPACHOS A DISTRIBUIDORES / CLIENTES
CREATE TABLE despachos (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo_despacho VARCHAR(20) UNIQUE NOT NULL,
    cliente_id INT NOT NULL,
    fecha_despacho DATETIME DEFAULT CURRENT_TIMESTAMP,
    observaciones TEXT,
    FOREIGN KEY (cliente_id) REFERENCES clientes(id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE despacho_detalles (
    id INT AUTO_INCREMENT PRIMARY KEY,
    despacho_id INT NOT NULL,
    variante_id INT NOT NULL,
    cantidad INT NOT NULL,
    FOREIGN KEY (despacho_id) REFERENCES despachos(id) ON DELETE CASCADE ON UPDATE CASCADE,
    FOREIGN KEY (variante_id) REFERENCES variantes_producto(id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS movimientos_inventario (
    id INT AUTO_INCREMENT PRIMARY KEY,
    material_id INT NOT NULL,
    usuario_id INT NOT NULL,
    tipo_movimiento ENUM('Entrada Pedido', 'Salida Produccion', 'Ajuste Manual') NOT NULL,
    cantidad DECIMAL(10, 2) NOT NULL,
    stock_anterior DECIMAL(10, 2) NOT NULL,
    stock_nuevo DECIMAL(10, 2) NOT NULL,
    observacion VARCHAR(255) DEFAULT NULL,
    fecha TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (material_id) REFERENCES materiales(id) ON DELETE CASCADE ON UPDATE CASCADE,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- INSERTAR USUARIO ADMINISTRADOR POR DEFECTO (Contraseña: admin123)
INSERT INTO usuarios (id, nombre, email, password, rol) VALUES
(1, 'Administrador del Sistema', 'admin@fabrica.com', '$2y$10$e0MYzXyjpJS7Pd0RVvHwHe1X.w9gD5pQ4wUqI3sTjO.wL/3L8ZqGy', 'administrador')
ON DUPLICATE KEY UPDATE 
    email = VALUES(email),
    password = VALUES(password),
    rol = VALUES(rol);
