package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.Despacho;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DespachoRepository extends JpaRepository<Despacho, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select despacho from Despacho despacho where despacho.id = :id")
    Optional<Despacho> findByIdForUpdate(@Param("id") int id);
}
