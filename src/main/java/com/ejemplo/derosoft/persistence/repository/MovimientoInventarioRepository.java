package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.MovimientoInventario;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Integer> {
}
