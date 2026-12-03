package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.Despacho;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DespachoRepository extends JpaRepository<Despacho, Integer> {
    @Query(value = "select * from despachos where id = :id for update", nativeQuery = true)
    Optional<Despacho> findByIdForUpdate(@Param("id") int id);
}
