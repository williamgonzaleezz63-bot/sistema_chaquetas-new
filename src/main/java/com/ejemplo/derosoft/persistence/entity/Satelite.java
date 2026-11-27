package com.ejemplo.derosoft.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "satelites")
public class Satelite extends BaseEntity {
    @Column(name = "nombre_taller", nullable = false, length = 100)
    private String nombreTaller;

    @Column(name = "encargado", length = 100)
    private String encargado;

    @Column(name = "telefono", length = 20)
    private String telefono;

    @Column(name = "direccion", length = 150)
    private String direccion;

    @Column(name = "tarifa_promedio_confeccion", precision = 10, scale = 2)
    private BigDecimal tarifaPromedioConfeccion;

    public Satelite() {
    }

    public String getNombreTaller() {
        return nombreTaller;
    }

    public void setNombreTaller(String nombreTaller) {
        this.nombreTaller = nombreTaller;
    }

    public String getEncargado() {
        return encargado;
    }

    public void setEncargado(String encargado) {
        this.encargado = encargado;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public BigDecimal getTarifaPromedioConfeccion() {
        return tarifaPromedioConfeccion;
    }

    public void setTarifaPromedioConfeccion(BigDecimal tarifaPromedioConfeccion) {
        this.tarifaPromedioConfeccion = tarifaPromedioConfeccion;
    }
}
