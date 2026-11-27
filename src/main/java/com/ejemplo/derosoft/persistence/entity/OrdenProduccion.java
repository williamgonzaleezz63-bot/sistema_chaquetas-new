package com.ejemplo.derosoft.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "ordenes_produccion")
public class OrdenProduccion extends BaseEntity {
    @Column(name = "codigo_op", nullable = false, unique = true, length = 20)
    private String codigoOp;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variante_id", nullable = false)
    private VarianteProducto variante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "satelite_id")
    private Satelite satelite;

    @Column(name = "cantidad_a_fabricar", nullable = false)
    private Integer cantidadAFabricar;

    @Column(name = "estado", length = 32)
    private String estado;

    @Column(name = "tarifa_pactada", precision = 10, scale = 2)
    private BigDecimal tarifaPactada;

    @Column(name = "fecha_creacion", insertable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_limite")
    private LocalDate fechaLimite;

    public OrdenProduccion() {
    }

    public String getCodigoOp() {
        return codigoOp;
    }

    public void setCodigoOp(String codigoOp) {
        this.codigoOp = codigoOp;
    }

    public VarianteProducto getVariante() {
        return variante;
    }

    public void setVariante(VarianteProducto variante) {
        this.variante = variante;
    }

    public Satelite getSatelite() {
        return satelite;
    }

    public void setSatelite(Satelite satelite) {
        this.satelite = satelite;
    }

    public Integer getCantidadAFabricar() {
        return cantidadAFabricar;
    }

    public void setCantidadAFabricar(Integer cantidadAFabricar) {
        this.cantidadAFabricar = cantidadAFabricar;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public BigDecimal getTarifaPactada() {
        return tarifaPactada;
    }

    public void setTarifaPactada(BigDecimal tarifaPactada) {
        this.tarifaPactada = tarifaPactada;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public LocalDate getFechaLimite() {
        return fechaLimite;
    }

    public void setFechaLimite(LocalDate fechaLimite) {
        this.fechaLimite = fechaLimite;
    }
}
