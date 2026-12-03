package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.VarianteProducto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VarianteProductoRepository extends JpaRepository<VarianteProducto, Integer> {
    List<VarianteProducto> findAllByProducto_Id(int productoId);

    @Query(value = "select * from variantes_producto where id = :id for update", nativeQuery = true)
    Optional<VarianteProducto> findByIdForUpdate(@Param("id") int id);
}
