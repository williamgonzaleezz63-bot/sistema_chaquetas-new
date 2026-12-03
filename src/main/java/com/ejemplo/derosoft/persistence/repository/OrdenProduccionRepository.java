package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.OrdenProduccion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OrdenProduccionRepository extends JpaRepository<OrdenProduccion, Integer> {
    @Query(value = "select * from ordenes_produccion where id = :id for update", nativeQuery = true)
    Optional<OrdenProduccion> findByIdForUpdate(@Param("id") int id);
}
