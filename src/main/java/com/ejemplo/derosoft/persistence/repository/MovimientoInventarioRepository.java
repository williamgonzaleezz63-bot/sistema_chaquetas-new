package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.MovimientoInventario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Integer> {
    List<MovimientoInventario> findAllByTipoMovimientoAndObservacion(String tipoMovimiento, String observacion);
}
