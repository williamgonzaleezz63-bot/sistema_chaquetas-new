package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.OrdenProduccion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OrdenProduccionRepository extends JpaRepository<OrdenProduccion, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select orden from OrdenProduccion orden where orden.id = :id")
    Optional<OrdenProduccion> findByIdForUpdate(@Param("id") int id);
}
