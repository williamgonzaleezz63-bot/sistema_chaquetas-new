package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.entity.Cliente;
import com.ejemplo.derosoft.persistence.entity.Proveedor;
import com.ejemplo.derosoft.persistence.entity.Satelite;
import com.ejemplo.derosoft.persistence.repository.ClienteRepository;
import com.ejemplo.derosoft.persistence.repository.ProveedorRepository;
import com.ejemplo.derosoft.persistence.repository.SateliteRepository;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BusinessDirectoryService {
    private final ClienteRepository clientes;
    private final ProveedorRepository proveedores;
    private final SateliteRepository satelites;

    public BusinessDirectoryService(ClienteRepository clientes, ProveedorRepository proveedores,
                                    SateliteRepository satelites) {
        this.clientes = clientes;
        this.proveedores = proveedores;
        this.satelites = satelites;
    }

    @Transactional
    public Cliente saveClient(Integer id, String company, String contact, String phone, String address) {
        requireName(company, "El nombre del cliente es obligatorio.");
        Cliente client = id == null ? new Cliente(company.trim(), contact, phone, address)
                : clientes.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El cliente no existe."));
        if (id != null) {
            client.setEmpresaNombre(company.trim());
            client.setContacto(contact);
            client.setTelefono(phone);
            client.setDireccion(address);
        }
        return clientes.save(client);
    }

    @Transactional
    public void deleteClient(int id) {
        requireId(id);
        if (!clientes.existsById(id)) {
            throw new IllegalArgumentException("El cliente no existe.");
        }
        clientes.deleteById(id);
    }

    @Transactional
    public Proveedor saveProvider(Integer id, String name, String contact, String phone, String email) {
        requireName(name, "El nombre del proveedor es obligatorio.");
        Proveedor provider = id == null ? new Proveedor(name.trim(), contact, phone, email)
                : proveedores.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El proveedor no existe."));
        if (id != null) {
            provider.setNombre(name.trim());
            provider.setContacto(contact);
            provider.setTelefono(phone);
            provider.setEmail(email);
        }
        return proveedores.save(provider);
    }

    @Transactional
    public void deleteProvider(int id) {
        requireId(id);
        if (!proveedores.existsById(id)) {
            throw new IllegalArgumentException("El proveedor no existe.");
        }
        proveedores.deleteById(id);
    }

    @Transactional
    public Satelite saveSatellite(Integer id, String name, String contact, String phone, String address,
                                  BigDecimal averageRate) {
        requireName(name, "El nombre del taller es obligatorio.");
        if (averageRate != null && averageRate.signum() < 0) {
            throw new IllegalArgumentException("La tarifa promedio no puede ser negativa.");
        }
        Satelite satellite = id == null ? new Satelite()
                : satelites.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("El taller no existe."));
        satellite.setNombreTaller(name.trim());
        satellite.setEncargado(contact);
        satellite.setTelefono(phone);
        satellite.setDireccion(address);
        satellite.setTarifaPromedioConfeccion(averageRate);
        return satelites.save(satellite);
    }

    @Transactional
    public void deleteSatellite(int id) {
        requireId(id);
        if (!satelites.existsById(id)) {
            throw new IllegalArgumentException("El taller no existe.");
        }
        satelites.deleteById(id);
    }

    private static void requireName(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }

    private static void requireId(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Selecciona un registro válido.");
        }
    }
}
