package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.DespachoDetalle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DespachoDetalleRepository extends JpaRepository<DespachoDetalle, Integer> {
    List<DespachoDetalle> findAllByDespacho_Id(int despachoId);
}
