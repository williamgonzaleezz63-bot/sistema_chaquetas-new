package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.VarianteProducto;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface VarianteProductoRepository extends JpaRepository<VarianteProducto, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select variante from VarianteProducto variante where variante.id = :id")
    Optional<VarianteProducto> findByIdForUpdate(@Param("id") int id);
}
