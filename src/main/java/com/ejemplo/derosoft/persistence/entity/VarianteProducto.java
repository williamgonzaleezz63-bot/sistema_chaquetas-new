package com.ejemplo.derosoft.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "variantes_producto")
public class VarianteProducto extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(name = "sku", nullable = false, unique = true, length = 50)
    private String sku;

    @Column(name = "genero", nullable = false, length = 16)
    private String genero;

    @Column(name = "color", nullable = false, length = 30)
    private String color;

    @Column(name = "talla", nullable = false, length = 8)
    private String talla;

    @Column(name = "stock_producto_terminado")
    private Integer stockProductoTerminado;

    public VarianteProducto() {
    }

    public Producto getProducto() {
        return producto;
    }

    public void setProducto(Producto producto) {
        this.producto = producto;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getGenero() {
        return genero;
    }

    public void setGenero(String genero) {
        this.genero = genero;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getTalla() {
        return talla;
    }

    public void setTalla(String talla) {
        this.talla = talla;
    }

    public Integer getStockProductoTerminado() {
        return stockProductoTerminado;
    }

    public void setStockProductoTerminado(Integer stockProductoTerminado) {
        this.stockProductoTerminado = stockProductoTerminado;
    }
}
