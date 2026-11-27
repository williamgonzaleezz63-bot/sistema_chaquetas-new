package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.Proveedor;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProveedorRepository extends JpaRepository<Proveedor, Integer> {
}
