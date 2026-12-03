package com.ejemplo.derosoft.persistence.repository;

import com.ejemplo.derosoft.persistence.entity.Material;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MaterialRepository extends JpaRepository<Material, Integer> {
    @Query(value = "select * from materiales where id = :id for update", nativeQuery = true)
    Optional<Material> findByIdForUpdate(@Param("id") int id);
}
